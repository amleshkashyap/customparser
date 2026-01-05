package com.example.configParser.customparser.data;

import com.example.configParser.customparser.annotations.ElementHeader;
import com.example.configParser.customparser.annotations.DataSource;
import com.example.configParser.customparser.annotations.NestedElement;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@AllArgsConstructor
@NoArgsConstructor
@DataSource("classpath:sample_kdc.conf")
public class KdcConfig {
    @ElementHeader("libdefaults")
    private DefaultConfig defaultConfig;

    @ElementHeader("logging")
    private LoggingConfig loggingConfig;

    @ElementHeader("realms")
    @NestedElement
    private Map<String, RealmConfig> realmConfig;

    @ElementHeader("dbmodules")
    private DbModuleConfig dbModuleConfig;
}
