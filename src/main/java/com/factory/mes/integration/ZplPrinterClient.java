package com.factory.mes.integration;

import com.factory.mes.common.BusinessException;
import com.factory.mes.entity.MaterialLot;
import com.factory.mes.repository.MaterialLotRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * TCP Socket Client gửi lệnh in tem mã vạch/QR chuẩn ZPL (Zebra Programming Language)
 * trực tiếp tới máy in công nghiệp Zebra/Bixolon qua cổng TCP 9100.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ZplPrinterClient {

    private final MaterialLotRepository lotRepository;
    private final MesRealtimeBroadcaster broadcaster;

    @Transactional(readOnly = true)
    public String buildLotLabelZpl(String lotNumber) {
        MaterialLot lot = lotRepository.findByLotNumber(lotNumber.trim())
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy mã Lô: " + lotNumber));
        String dateStr = lot.getReceivedAt() != null
                ? lot.getReceivedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
                : LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        String productCode = lot.getProduct().getCode();
        String productName = lot.getProduct().getName();
        String qty = lot.getRemainingQuantity() + " " + lot.getProduct().getUom();

        return String.join("\n",
                "^XA",
                "^CI28",
                "^FO30,25^A0N,28,28^FDSEGYUNG VINA - MES LOT LABEL^FS",
                "^FO30,62^GB520,2,2^FS",
                "^FO30,80^A0N,26,26^FDLOT: " + lot.getLotNumber() + "^FS",
                "^FO30,115^A0N,22,22^FDP/N: " + productCode + " - " + productName + "^FS",
                "^FO30,148^A0N,22,22^FDQTY: " + qty + " | DATE: " + dateStr + "^FS",
                "^FO380,78^BQN,2,5^FDLA," + lot.getLotNumber() + "^FS",
                "^FO30,195^BCN,60,Y,N,N^FD" + lot.getLotNumber() + "^FS",
                "^XZ"
        );
    }

    public boolean sendRawZpl(String host, int port, String zpl, String lotNumber) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), 2500);
            socket.setSoTimeout(2500);
            try (OutputStream os = socket.getOutputStream()) {
                os.write(zpl.getBytes(StandardCharsets.UTF_8));
                os.flush();
            }
            broadcaster.broadcast(MachineEventMessage.builder()
                    .eventId(UUID.randomUUID().toString().substring(0, 8))
                    .protocol("ZPL_PRINTER")
                    .eventType("ZPL_PRINT")
                    .targetCode(lotNumber)
                    .rawPayload(host + ":" + port)
                    .status("SENT")
                    .message("Đã gửi lệnh in tem ZPL cho lô " + lotNumber + " tới " + host + ":" + port)
                    .timestamp(LocalDateTime.now())
                    .build());
            return true;
        } catch (IOException e) {
            log.warn("Không kết nối được máy in ZPL tại {}:{} ({}) — trả về bản preview.", host, port, e.getMessage());
            broadcaster.broadcast(MachineEventMessage.builder()
                    .eventId(UUID.randomUUID().toString().substring(0, 8))
                    .protocol("ZPL_PRINTER")
                    .eventType("ZPL_PRINT")
                    .targetCode(lotNumber)
                    .rawPayload(host + ":" + port)
                    .status("PREVIEW")
                    .message("Chưa có máy in thật tại " + host + ":" + port + " — đã tạo mã ZPL xem trước.")
                    .timestamp(LocalDateTime.now())
                    .build());
            return false;
        }
    }
}
