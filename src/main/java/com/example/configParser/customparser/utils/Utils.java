package com.example.configParser.customparser.utils;

public class Utils {
    public static String capitalize(String key) {
        StringBuilder sb = new StringBuilder(key);
        sb.setCharAt(0, Character.toUpperCase(key.charAt(0)));
        return sb.toString();
    }
}
