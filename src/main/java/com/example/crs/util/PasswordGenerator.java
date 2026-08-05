package com.example.crs.util;

public class PasswordGenerator {
    
    public static String generatePassword(String username, String email, String mobile) {
        if (username == null || username.isEmpty()) {
            throw new IllegalArgumentException("Username is required for password generation");
        }
        if (email == null || email.isEmpty()) {
            throw new IllegalArgumentException("Email is required for password generation");
        }
        if (mobile == null || mobile.isEmpty()) {
            throw new IllegalArgumentException("Mobile is required for password generation");
        }
        
        // Get first 3 letters of username (uppercase)
        String usernamePrefix = username.length() >= 3 
            ? username.substring(0, 3).toUpperCase() 
            : username.toUpperCase();
        
        // Get first 3 letters of email
        String emailPrefix = email.length() >= 3 
            ? email.substring(0, 3) 
            : email;
        
        // Get first 3 letters/digits of mobile
        String mobilePrefix = mobile.length() >= 3 
            ? mobile.substring(0, 3) 
            : mobile;
        
        // Combine: first 3 letters of username + first 3 letters of email + first 3 letters of mobile
        String password = usernamePrefix + emailPrefix + mobilePrefix;
        
        return password;
    }
}

