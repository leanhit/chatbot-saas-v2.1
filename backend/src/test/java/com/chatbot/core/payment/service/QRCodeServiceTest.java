package com.chatbot.core.payment.service;

import com.chatbot.core.payment.gateway.service.QRCodeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class QRCodeServiceTest {

    private QRCodeService qrCodeService;

    @BeforeEach
    void setUp() {
        qrCodeService = new QRCodeService();
    }

    @Test
    void testGenerateQRCodeCRC() {
        BigDecimal amount = new BigDecimal("50000");
        String referenceCode = "PAYTEST123456";
        String description = "Nap tien test";
        
        String qrContent = qrCodeService.generateQRCode(amount, referenceCode, description);
        
        assertEquals(
            "00020101021253037045405500005802VN5910Le The Anh6011HO CHI MINH"
                + "38540010A00000072701240006970418011088083868790208QRIBFTTA"
                + "62170813PAYTEST1234566304CB3D",
            qrContent);
    }

    @Test
    void rejectsFractionalDongAmount() {
        assertThrows(IllegalArgumentException.class, () ->
            qrCodeService.generateQRCode(new BigDecimal("100.50"), "PAYTEST123456", "test"));
    }

    @Test
    void testGetBankInfo() {
        QRCodeService.BankInfo bankInfo = qrCodeService.getBankInfo();
        assertEquals("BIDV", bankInfo.getBankName());
        assertEquals("8808386879", bankInfo.getAccountNumber());
        assertEquals("Le The Anh", bankInfo.getAccountName());
    }

    @Test
    void generateQRImageReturnsPngBytes() {
        byte[] image = Base64.getDecoder().decode(qrCodeService.generateQRImage("QR payload"));

        assertArrayEquals(
            new byte[] {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A},
            java.util.Arrays.copyOf(image, 8));
    }
}
