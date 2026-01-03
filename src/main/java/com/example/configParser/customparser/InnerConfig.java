package com.example.configParser.customparser;

import lombok.Data;

import java.lang.reflect.Field;

@Data
public class InnerConfig {
    private String name;
    private String fieldName;
    private Field field;

    public InnerConfig(String name, String fieldName, Field field) {
        this.name = name;
        this.fieldName = fieldName;
        this.field = field;
    }
}
