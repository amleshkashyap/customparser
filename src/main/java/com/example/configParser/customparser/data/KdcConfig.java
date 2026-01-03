package com.example.configParser.customparser.data;

import com.example.configParser.customparser.annotations.ElementHeader;
import com.example.configParser.customparser.annotations.ElementPropertySource;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.java.Log;

@Data
@AllArgsConstructor
@NoArgsConstructor
@ElementPropertySource("classpath:sample_kdc.conf")
public class KdcConfig {
    @ElementHeader("libdefaults")
    private DefaultConfig defaultConfig;
    @ElementHeader("logging")
    private LoggingConfig loggingConfig;
}
