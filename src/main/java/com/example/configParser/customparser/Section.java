package com.example.configParser.customparser;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.lang.reflect.Field;

@Data
@NoArgsConstructor
public abstract class Section {
     protected String name;
     protected String fieldName;
     protected Field field;

     public Section(String name, String fieldName, Field field) {
         this.name = name;
         this.fieldName = fieldName;
         this.field = field;
    }
}
