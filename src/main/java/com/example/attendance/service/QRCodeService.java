package com.example.attendance.service;

import com.example.attendance.entity.User;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.common.BitMatrix;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.time.format.DateTimeFormatter;

@Service
public class QRCodeService {
    
    public byte[] generateQRCodeImage(String text, int width, int height) throws WriterException {
        QRCodeWriter qrCodeWriter = new QRCodeWriter();
        BitMatrix bitMatrix = qrCodeWriter.encode(text, BarcodeFormat.QR_CODE, width, height);
        
        ByteArrayOutputStream pngOutputStream = new ByteArrayOutputStream();
        try {
            MatrixToImageWriter.writeToStream(bitMatrix, "PNG", pngOutputStream);
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate QR code image", e);
        }
        return pngOutputStream.toByteArray();
    }
    
    public String generateQRCodeData(User user) {
        return String.format("USER:%s:%s:%s:%s", 
            user.getUserId(), 
            user.getEmail(),
            user.getFirstName(),
            user.getLastName()
        );
    }

    public String generateQRCodeData(String userId, String email, String firstName, String lastName) {
        return String.format("USER:%s:%s:%s:%s", 
            userId, 
            email,
            firstName,
            lastName
        );
    }
}