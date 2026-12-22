package com.chatbot.core.payment.gateway.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import java.io.ByteArrayOutputStream;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import com.chatbot.core.payment.gateway.config.PaymentBankConfig;
import org.springframework.beans.factory.annotation.Autowired;

@Service
@RequiredArgsConstructor
@Slf4j
public class QRCodeService {

    @Autowired
    private PaymentBankConfig bankConfig;

    /**
     * Generate QR code content for bank transfer
     * This implements the VietQR standard
     */
    public String generateQRCode(BigDecimal amount, String referenceCode, String description) {
        log.info("📱 Generating QR code for amount: {}, reference: {}", amount, referenceCode);

        StringBuilder qrBuilder = new StringBuilder();
        qrBuilder.append(tlv("00", "01"));
        qrBuilder.append(tlv("01", "12"));
        qrBuilder.append(tlv("53", "704"));
        qrBuilder.append(tlv("54", formatAmount(amount)));
        qrBuilder.append(tlv("58", "VN"));
        qrBuilder.append(tlv("59", safeMerchantName()));
        qrBuilder.append(tlv("60", "HO CHI MINH"));
        String beneficiary = tlv("00", bankBin()) + tlv("01", accountNumber());
        String merchantAccount = tlv("00", "A000000727")
            + tlv("01", beneficiary)
            + tlv("02", "QRIBFTTA");
        qrBuilder.append(tlv("38", merchantAccount));
        String additionalData = tlv("08", safeReference(referenceCode));
        qrBuilder.append(tlv("62", additionalData));
        String crc = calculateCRC(qrBuilder.toString() + "6304");
        qrBuilder.append("63").append("04").append(crc);

        String qrContent = qrBuilder.toString();
        log.info("✅ QR code generated for reference: {}", referenceCode);

        return qrContent;
    }

    /**
     * Get bank information for display
     */
    public BankInfo getBankInfo() {
        return BankInfo.builder()
                .bankName(bankName())
                .accountNumber(accountNumber())
                .accountName(accountName())
                .branch(branch())
                .build();
    }

    private String bankName() {
        return bankConfig == null ? "BIDV" : bankConfig.getBankName();
    }

    private String accountNumber() {
        return bankConfig == null ? "8808386879" : bankConfig.getAccountNumber();
    }

    private String accountName() {
        return bankConfig == null ? "Le The Anh" : bankConfig.getAccountName();
    }

    private String branch() {
        return bankConfig == null ? "Ho Chi Minh City" : bankConfig.getBranch();
    }

    private String bankBin() {
        return bankConfig == null ? "970418" : bankConfig.getBankBin();
    }

    private String safeMerchantName() {
        String name = accountName();
        if (name == null || name.isBlank()) return "CHATBOT SaaS";
        return name.length() <= 25 ? name : name.substring(0, 25);
    }

    /**
     * Format amount for QR code (7 digits, no decimal)
     */
    private String formatAmount(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("QR amount must be positive");
        }
        if (amount.stripTrailingZeros().scale() > 0) {
            throw new IllegalArgumentException("VND QR amount must be a whole number");
        }
        return amount.toBigIntegerExact().toString();
    }

    /**
     * Calculate CRC-16 for QR code
     */
    private String calculateCRC(String data) {
        // CRC-16/CCITT-FALSE as required by EMVCo payloads.
        int crc = 0xFFFF;
        for (byte value : data.getBytes(StandardCharsets.UTF_8)) {
            crc ^= ((value & 0xFF) << 8);
            for (int j = 0; j < 8; j++) {
                if ((crc & 0x8000) != 0) {
                    crc = (crc << 1) ^ 0x1021;
                } else {
                    crc = crc << 1;
                }
            }
        }
        return String.format("%04X", crc & 0xFFFF);
    }

    private String tlv(String tag, String value) {
        if (value == null) value = "";
        return tag + String.format("%02d", value.getBytes(StandardCharsets.UTF_8).length) + value;
    }

    private String safeReference(String referenceCode) {
        if (referenceCode == null) return "";
        return referenceCode.replaceAll("[^A-Za-z0-9.-]", "");
    }

    /**
     * Generate QR code image (base64 encoded)
     * This would use a QR code library in production
     */
    public String generateQRImage(String qrContent) {
        log.info("📱 Generating QR image");
        try {
            BitMatrix matrix = new QRCodeWriter().encode(
                qrContent, BarcodeFormat.QR_CODE, 512, 512);
            BufferedImage image = MatrixToImageWriter.toBufferedImage(matrix);
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            if (!ImageIO.write(image, "png", output)) {
                throw new IllegalStateException("PNG writer is unavailable");
            }
            return Base64.getEncoder().encodeToString(output.toByteArray());
        } catch (Exception e) {
            throw new IllegalStateException("Failed to generate QR image", e);
        }
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class BankInfo {
        private String bankName;
        private String accountNumber;
        private String accountName;
        private String branch;
    }
}
