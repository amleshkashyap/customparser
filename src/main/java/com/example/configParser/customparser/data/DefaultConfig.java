package com.example.configParser.customparser.data;

import com.example.configParser.customparser.annotations.ElementValue;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class DefaultConfig {
    @ElementValue("ports")
    private String ports;

    @ElementValue("address")
    private String address;
}