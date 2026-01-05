package com.example.configParser.customparser.data;

import com.example.configParser.customparser.annotations.ElementValue;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DbModuleConfig {
    @ElementValue("imaginary")
    private String imaginary;
}
