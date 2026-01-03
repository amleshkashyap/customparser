package com.example.configParser.customparser;

import com.example.configParser.customparser.annotations.ElementValue;
import lombok.Data;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

@Data
public class ConfigHeader {
    private String name;
    private String fieldName;
    private Field field;
    private Class<?> headerClass;
    private Object headerClassInstance;
    private List<String> comments;
    private List<InnerConfig> innerConfigs;

    public ConfigHeader(String name, String fieldName, Class<?> headerClass, Field field) {
        this.name = name;
        this.fieldName = fieldName;
        this.field = field;
        this.headerClass = headerClass;
        this.innerConfigs = new ArrayList<>();
        this.comments = new ArrayList<>();
    }

    public void buildInnerConfigs() {
        Field[] fields = this.headerClass.getDeclaredFields();
        for (Field f: fields) {
            if (f.isAnnotationPresent(ElementValue.class)) {
                ElementValue eValue = f.getAnnotation(ElementValue.class);
                InnerConfig innerConfig = new InnerConfig(eValue.value(), f.getName(), f);
                this.innerConfigs.add(innerConfig);
            }
        }
    }
}
