package com.example.xposedfloatingwindow;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.IOException;

public class PngUnlock {
    
    private static final byte[] XOR_KEY = "Tr4LeT&1103$Secure#Key".getBytes();
    
    private static final byte[] FAKE_HEADER = {0x06, 0x3A, 0x69, 0x2B, 0x4B, 0x13, 0x6B, 0x78};
    
    public static Bitmap loadEncryptedPng(Context context, String assetPath) {
        InputStream is = null;
        try {
            is = context.getAssets().open(assetPath);
            byte[] encryptedData = new byte[is.available()];
            int bytesRead = is.read(encryptedData);
            if (bytesRead <= 0) return null;
            
            byte[] dataWithoutHeader = removeFakeHeader(encryptedData);
            if (dataWithoutHeader == null) return null;
            
            byte[] decryptedData = xorDecrypt(dataWithoutHeader);
            return BitmapFactory.decodeByteArray(decryptedData, 0, decryptedData.length);
            
        } catch (Exception e) {
            return null;
        } finally {
            if (is != null) {
                try { is.close(); } catch (IOException e) {}
            }
        }
    }
    
    private static byte[] removeFakeHeader(byte[] data) {
        if (data.length <= FAKE_HEADER.length) {
            return null;
        }
        
        boolean headerValid = true;
        for (int i = 0; i < FAKE_HEADER.length; i++) {
            if (data[i] != FAKE_HEADER[i]) {
                headerValid = false;
            }
        }
        
        if (!headerValid) {
            return null;
        }
        
        byte[] realData = new byte[data.length - FAKE_HEADER.length];
        System.arraycopy(data, FAKE_HEADER.length, realData, 0, realData.length);
        return realData;
    }
    
    private static byte[] xorDecrypt(byte[] data) {
        byte[] decrypted = new byte[data.length];
        for (int i = 0; i < data.length; i++) {
            decrypted[i] = (byte) (data[i] ^ XOR_KEY[i % XOR_KEY.length]);
        }
        return decrypted;
    }
    
    public static Bitmap getArrowPng(Context context) {
        return loadEncryptedPng(context, "png/arrow.png");
    }
    
    public static Bitmap getIconPng(Context context) {
        return loadEncryptedPng(context, "png/icon.png");
    }
    
    public static Bitmap getImagePng(Context context) {
        return loadEncryptedPng(context, "png/image.png");
    }
   
}