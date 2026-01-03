package com.example.configParser.customparser.data;

import com.example.configParser.customparser.annotations.ElementValue;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class LoggingConfig {
    @ElementValue("kdc")
    private String kdc;

    @ElementValue("admin_server")
    private String adminServer;
}
