package com.example.configParser.customparser.data;

import com.example.configParser.customparser.annotations.ElementValue;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class RealmConfig {
    @ElementValue("database_name")
    private String databaseName;

    @ElementValue("master_key_type")
    private String masterKeyType;

    @ElementValue("max_life")
    private String maxLife;
}
