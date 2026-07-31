package com.factory.mes.integration;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * TCP Socket Server (java.net.ServerSocket) nhận gói tin trực tiếp từ PLC, máy đo AOI,
 * cân điện tử, súng quét mã vạch qua mạng LAN nhà xưởng (newline-delimited frame).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TcpEquipmentSocketServer implements SmartLifecycle {

    private final MachineEventRouterService routerService;

    @Value("${mes.tcp.enabled:true}")
    private boolean enabled;

    @Value("${mes.tcp.port:9001}")
    private int configuredPort;

    private ServerSocket serverSocket;
    private ExecutorService executor;
    private final AtomicBoolean running = new AtomicBoolean(false);

    @Override
    public void start() {
        if (!enabled || running.get()) {
            return;
        }
        try {
            serverSocket = new ServerSocket(configuredPort);
            executor = Executors.newCachedThreadPool(r -> {
                Thread t = new Thread(r, "mes-tcp-worker");
                t.setDaemon(true);
                return t;
            });
            running.set(true);
            executor.submit(this::acceptLoop);
            log.info("MES TCP Socket Server đang lắng nghe tại port {}", getActualPort());
        } catch (IOException e) {
            log.error("Không thể khởi động TCP Socket Server tại port {}: {}", configuredPort, e.getMessage());
        }
    }

    private void acceptLoop() {
        while (running.get() && serverSocket != null && !serverSocket.isClosed()) {
            try {
                Socket client = serverSocket.accept();
                executor.submit(() -> handleClient(client));
            } catch (SocketException se) {
                if (running.get()) {
                    log.warn("TCP Socket accept interrupted: {}", se.getMessage());
                }
            } catch (IOException e) {
                log.error("Lỗi chấp nhận kết nối TCP: {}", e.getMessage());
            }
        }
    }

    private void handleClient(Socket socket) {
        String remote = socket.getRemoteSocketAddress().toString();
        try (socket;
             BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             BufferedWriter out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8))) {

            String line;
            while ((line = in.readLine()) != null) {
                if ("QUIT".equalsIgnoreCase(line.trim())) {
                    out.write("BYE\n");
                    out.flush();
                    break;
                }
                MachineEventMessage res = routerService.routeFrame("TCP_SOCKET", line);
                out.write(res.getStatus() + "|" + res.getMessage() + "\n");
                out.flush();
            }
        } catch (IOException e) {
            log.debug("TCP client {} ngắt kết nối: {}", remote, e.getMessage());
        }
    }

    /**
     * Tiện ích gửi thử 1 gói tin TCP loopback (dùng cho nút test trên Dashboard & Integration Test).
     */
    public String sendLoopbackFrame(String frame) {
        int port = getActualPort();
        if (port <= 0) {
            throw new IllegalStateException("TCP Socket Server chưa được khởi động.");
        }
        try (Socket socket = new Socket("127.0.0.1", port);
             BufferedWriter out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
             BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))) {
            socket.setSoTimeout(3000);
            out.write(frame.trim() + "\n");
            out.flush();
            return in.readLine();
        } catch (IOException e) {
            throw new IllegalStateException("Không thể gửi gói tin TCP tới 127.0.0.1:" + port + ": " + e.getMessage(), e);
        }
    }

    public int getActualPort() {
        return serverSocket != null ? serverSocket.getLocalPort() : -1;
    }

    @Override
    public void stop() {
        running.set(false);
        if (serverSocket != null) {
            try {
                serverSocket.close();
            } catch (IOException ignored) {
            }
        }
        if (executor != null) {
            executor.shutdownNow();
        }
        log.info("MES TCP Socket Server đã dừng.");
    }

    @Override
    public boolean isRunning() {
        return running.get();
    }
}
