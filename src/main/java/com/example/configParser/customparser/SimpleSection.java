package com.example.configParser.customparser;

import lombok.Data;

import java.lang.reflect.Field;

@Data
public class SimpleSection extends Section {

    public SimpleSection(String name, String fieldName, Field field) {
        this.name = name;
        this.fieldName = fieldName;
        this.field = field;
    }
}
