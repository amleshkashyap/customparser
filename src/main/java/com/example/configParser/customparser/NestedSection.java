package com.example.configParser.customparser;

import lombok.Data;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Data
public class NestedSection extends Section {
    private List<SimpleSection> simpleSectionTemplate;

    public NestedSection(List<SimpleSection> simpleSectionTemplate) {
        this.simpleSectionTemplate = simpleSectionTemplate;
    }
}
