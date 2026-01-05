package com.example.configParser.customparser;

import com.example.configParser.customparser.annotations.ElementHeader;
import com.example.configParser.customparser.annotations.DataSource;
import com.example.configParser.customparser.annotations.NestedElement;
import com.example.configParser.customparser.data.KdcConfig;
import com.example.configParser.customparser.data.RealmConfig;
import com.example.configParser.customparser.utils.Utils;
import lombok.Data;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.lang.reflect.*;
import java.util.*;

/**
 * Get the headers
 *   - store header value and field value
 *   - store header value and field type
 *   - each field type
 *     - check the value annotations
 *     - create a map of value value and field value
 */

@Data
public class Config {
    private List<ConfigHeader> configHeaders;
    private Object sourceClassInstance;
    private Class<?> sourceClass;
    private String sourceFile;

    private enum States {
        /**
         * [ has been encountered without encountering a ]
         */
        OPENHEADER,

        /**
         * ] has been encountered for a corresponding [
         */
        CLOSEDHEADER,

        /**
         * a header name within [] has been parsed, now inner contents have to be analyzed
         */
        OPENSECTION,

        /**
         * a subsection with = { has been found - its inner contents have to be parsed
         */
        OPENSUBSECTION,

        /**
         * a subsection's } has been found - next can be a new subsection, a new header or end of file
         */
        CLOSEDSUBSECTION,

        /**
         * a = has been found without a { for a subsection
         */
        FOUNDEQUALS,
    }

    private static final String COMMENT_LINE_KEY_CONSTANT = "COMMENT_LINE_KEY_CONSTANT";

    private States state = States.CLOSEDHEADER;

    public static <T> Config newInstance(Class<T> sourceClass) throws Exception {
        Config config = new Config();
        config.setSourceClass(sourceClass);
        Constructor<?> constructor = sourceClass.getConstructor();
        config.setSourceClassInstance(constructor.newInstance());
        if (sourceClass.isAnnotationPresent(DataSource.class)) {
            DataSource propertySource = sourceClass.getAnnotation(DataSource.class);
            // URL url = Config.class.getClassLoader().getResource("/" + propertySource.value());
            config.setSourceFile(propertySource.value().split("classpath:")[1]);
        } else {
            throw new RuntimeException("DataSource Not Found, Can't Create Config");
        }

        Field[] fields = sourceClass.getDeclaredFields();
        for (Field f: fields) {
            if (f.isAnnotationPresent(ElementHeader.class)) {
                boolean isSimple = true;
                ElementHeader eHeader = f.getAnnotation(ElementHeader.class);
                Class<?> headerClass;
                if (f.isAnnotationPresent(NestedElement.class)) {
                    isSimple = false;
                    headerClass = getNestedHeaderClass(f);
                } else {
                    headerClass = f.getType();
                }
                ConfigHeader ch = new ConfigHeader(eHeader.value(), f.getName(), headerClass, f, isSimple);
                ch.buildSections();
                config.addToConfigHeaders(ch);
            }
        }
        return config;
    }

    public static Class<?> getNestedHeaderClass(Field f) {
        Type genericType = f.getGenericType();
        if (genericType instanceof ParameterizedType) {
            ParameterizedType pType = (ParameterizedType) genericType;
            Type valueType = pType.getActualTypeArguments()[1];
            if (valueType instanceof Class) {
                return (Class<?>) valueType;
            } else {
                throw new RuntimeException("Invalid Value Type For Nested Element");
            }
        }
        throw new RuntimeException("Invalid Type For Nested Element");
    }

    private void addToConfigHeaders(ConfigHeader ch) {
        this.configHeaders.add(ch);
    }

    public Config() {
        this.configHeaders = new ArrayList<>();
    }

    public void printData(Map<String, Object> parsedData) {
        for (String key: parsedData.keySet()) {
            System.out.println(key);
            if (key.equals("realms")) {
                Map<String, Object> innerData = (Map<String, Object>) parsedData.get(key);
                for (String innerKey: innerData.keySet()) {
                    System.out.println(innerKey);
                    System.out.println(innerData.get(innerKey));
                }
            } else {
                System.out.println(parsedData.get(key));
            }
        }
    }

    public Object unmarshal() throws Exception {
        Map<String, Object> parsedData = this.parse(this.sourceFile);
        // printData(parsedData);
        this.mapParsedDataToConfig(parsedData);
        return this.getSourceClassInstance();
    }

    public Optional<ConfigHeader> findConfigHeaderByName(String header) {
        for (ConfigHeader cHeader: this.configHeaders) {
            if (cHeader.getName().equals(header)) {
                return Optional.of(cHeader);
            }
        }
        return Optional.empty();
    }

    public void setSimpleHeaderObject(ConfigHeader configHeader) throws Exception {
        String headerMethodName = "set" + Utils.capitalize(configHeader.getFieldName());
        Method headerMethod = this.sourceClass.getMethod(headerMethodName, configHeader.getHeaderClass());
        headerMethod.invoke(this.sourceClassInstance, configHeader.getHeaderClassInstance());
    }

    public void setNestedHeaderObject(ConfigHeader configHeader) throws Exception {
        String headerMethodName = "set" + Utils.capitalize(configHeader.getFieldName());
        Method headerMethod = this.sourceClass.getMethod(headerMethodName, Map.class);
        headerMethod.invoke(this.sourceClassInstance, configHeader.getHeaderClassInstance());
    }

    /**
     * parsed data -
     *   {
     *     "realms": {
     *         "ATHENA.MIT.EDU": {
     *             "database_name": "ldap",
     *             "max_key_life": "12h 0m 0s",
     *             "master_key_type": "aes256-cts-hmac-sha1-96",
     *             "COMMENT_LINE_KEY_CONSTANT": []
     *         },
     *         "DEMENTIA.ORG": {
     *             "database_name": "ldap",
     *             "max_key_life": "12h 0m 0s",
     *             "master_key_type": "aes256-cts-hmac-sha1-96",
     *             "COMMENT_LINE_KEY_CONSTANT": []
     *         }
     *     },
     *     "logging": {
     *         "kdc": "/var/kdc/log",
     *         "admin_server": "/var/kdc/adminserver",
     *         "COMMENT_LINE_KEY_CONSTANT": []
     *     },
     *     "libdefaults": {
     *         "ports": "700,800",
     *         "address": "localhost",
     *         "COMMENT_LINE_KEY_CONSTANT": []
     *     },
     *     "COMMENT_LINE_KEY_CONSTANT": []
     *   }
     *
     *   config -
     *   {
     *     "LoggingConfig": {
     *         "kdc": "",
     *         "adminServer": ""
     *     },
     *     "DefaultConfig": {
     *         "ports": "",
     *         "address": ""
     *     },
     *     Map: {
     *       "String": {
     *         "database_name": "",
     *         "max_key_life": "",
     *         "master_key_type": ""
     *     }
     *   }
     */

    public void mapParsedDataToConfig(Map<String, Object> parsedData) throws Exception {
        for (String header: parsedData.keySet()) {
            if (header.equals(COMMENT_LINE_KEY_CONSTANT)) {
                // do something
                continue;
            }
            Optional<ConfigHeader> cHeader = this.findConfigHeaderByName(header);
            if (!cHeader.isPresent()) {
                continue;
            }
            ConfigHeader configHeader = cHeader.get();
            Map<String, Object> innerParsedData = (Map<String, Object>) parsedData.get(header);
            if (configHeader.isSimple()) {
                configHeader.instantiateSimpleHeader();
                configHeader.handleSimpleHeader(innerParsedData);
                this.setSimpleHeaderObject(configHeader);
            } else {
                //
                configHeader.instantiateNestedHeader();
                configHeader.handleNestedHeader(innerParsedData);
                this.setNestedHeaderObject(configHeader);
            }
        }
    }

    /**
     * Assumptions:
     *   - comment will start with ';' or '#'
     *   - header will have no leading or trailing whitespaces
     * @param fileName
     */
    public Map<String, Object> parse(String fileName) {
        Map<String, Object> results = new HashMap<>();
        try (BufferedReader reader = new BufferedReader(new FileReader(fileName))) {
            String line;
            List<String> comments = new ArrayList<>();
            String header = "";
            while((line = reader.readLine()) != null) {
                line.trim();
                if (line.isEmpty()) {
                    continue;
                }
                char firstChar = line.charAt(0);
                char lastChar = line.charAt(line.length() - 1);
                if (this.state.equals(States.CLOSEDHEADER)) {
                    header = "";
                    if (firstChar == '[') {
                        if (lastChar == ']') {
                            header = line.substring(1, line.length() - 1);
                            this.state = States.OPENSECTION;
                            results.put(header, this.parseSection(reader));
                        } else {
                            header = line.substring(1);
                            this.state = States.OPENHEADER;
                        }
                    } else if (firstChar == '#' || firstChar == ';') {
                        comments.add(line.substring(1));
                    }
                } else if (this.state.equals(States.OPENHEADER)) {
                    if (line.charAt(line.length() - 1) == ']') {
                        header += line.substring(0, line.length() - 1);
                        this.state = States.OPENSECTION;
                        results.put(header, this.parseSection(reader));
                    } else {
                        header += line;
                    }
                }
            }
            results.put(COMMENT_LINE_KEY_CONSTANT, comments);
        } catch (IOException ex) {
            ex.printStackTrace();
        }
        return results;
    }

    public Map<String, Object> parseSection(BufferedReader reader) throws IOException {
        Map<String, Object> results = new HashMap<>();
        String line;
        String nestedKey = null;
        while((line = reader.readLine()) != null) {
            line = line.trim();
            if (line.isEmpty()) {
                continue;
            }
            char firstChar = line.charAt(0);
            if (this.state.equals(States.OPENSECTION)) {
                if (line.contains("=")) {
                    String[] temp = line.split("=");
                    nestedKey = temp[0].trim();
                    if (temp.length == 1 || temp[1].trim().isEmpty()) {
                        this.state = States.FOUNDEQUALS;
                    } else if (temp[1].trim().equals("{")) {
                        this.state = States.OPENSUBSECTION;
                        Map<String, Object> tResult = new HashMap<>();
                        this.parseNestedInnerSection(reader, tResult);
                        results.put(nestedKey, tResult);
                    } else {
                        results.put(nestedKey, temp[1].trim());
                        this.parseInnerSection(reader, results);
                        break;
                    }
                }
            } else if (this.state.equals(States.CLOSEDSUBSECTION)) {
                if (line.contains("=")) {
                    String[] temp = line.split("=");
                    nestedKey = temp[0].trim();
                    if (temp.length == 2) {
                        this.state = States.OPENSUBSECTION;
                        Map<String, Object> tResult = new HashMap<>();
                        this.parseNestedInnerSection(reader, tResult);
                        results.put(nestedKey, tResult);
                    } else {
                        this.state = States.FOUNDEQUALS;
                    }
                } else if (firstChar == '[') {
                    reader.reset();
                    break;
                }
            } else if (this.state.equals(States.CLOSEDHEADER)) {
                break;
            } else if (this.state.equals(States.FOUNDEQUALS)) {
                if (firstChar == '{') {
                    this.state = States.OPENSUBSECTION;
                    Map<String, Object> tResult = new HashMap<>();
                    this.parseNestedInnerSection(reader, tResult);
                    results.put(nestedKey, tResult);
                }
            }
            reader.mark(8192);
        }
        this.state = States.CLOSEDHEADER;
        return results;
    }

    /**
     * Assumptions:
     *   - key will have no '=' in its name
     *   - key and value will be separated by '='
     *   - key and value will have no leading and trailing whitespaces
     *   - key and value will be in one line
     *   - lines whose first character after trimming is ';' or '#' will be counted as comments
     *   - empty lines are acceptable
     * @param reader
     * @return
     * @throws IOException
     */
    public void parseInnerSection(BufferedReader reader, Map<String, Object> result) throws IOException {
        String line;
        List<String> comments = new ArrayList<>();
        while((line = reader.readLine()) != null) {
            line = line.trim();
            if (line.isEmpty()) {
                continue;
            }
            char firstChar = line.charAt(0);
            if (line.contains("=")) {
                String[] temp = line.split("=");
                result.put(temp[0].trim(), temp[1].trim());
            } else if (firstChar == '#' || firstChar == ';') {
                comments.add(line.substring(1));
            } else if (firstChar == '[') {
                reader.reset();
                break;
            }
            reader.mark(8192);
        }
        result.put(COMMENT_LINE_KEY_CONSTANT, comments);
        // either the file has ended, or the header has ended
        this.state = States.CLOSEDHEADER;
    }

    /**
     * Assumptions are same as parseInnerSection except -
     *   - a subsection will be considered closed iff the first character of the line is a }
     *   - a subsection will be considered open once a non-empty line with '=' is found after closing a subsection,
     *     ie, subsection name should be contained within a line
     * @param reader
     * @return
     * @throws IOException
     */
    public void parseNestedInnerSection(BufferedReader reader, Map<String, Object> result) throws IOException {
        String line;
        List<String> comments = new ArrayList<>();
        while((line = reader.readLine()) != null) {
            line = line.trim();
            if (line.isEmpty()) {
                continue;
            }
            char firstChar = line.charAt(0);
            if (line.contains("=")) {
                String[] temp = line.split("=");
                result.put(temp[0].trim(), temp[1].trim());
            } else if (firstChar == '#' || firstChar == ';') {
                comments.add(line.substring(1));
            } else if (firstChar == '}') {
                break;
            }
            reader.mark(8192);
        }
        result.put(COMMENT_LINE_KEY_CONSTANT, comments);
        this.state = States.CLOSEDSUBSECTION;
    }

    public static void main(String[] args) throws Exception {
        Config config = Config.newInstance(KdcConfig.class);
        KdcConfig kdcConfig = (KdcConfig) config.unmarshal();
        System.out.println(kdcConfig);
        assert kdcConfig.getDefaultConfig().getPorts().equals("700,800") : "Invalid Port Value";
        assert kdcConfig.getDefaultConfig().getAddress().equals("localhost"): "Invalid Host Value";
        assert kdcConfig.getLoggingConfig().getKdc().equals("/var/kdc/log"): "Invalid KDC Log Value";
        assert kdcConfig.getLoggingConfig().getAdminServer().equals("/var/kdc/adminserver"): "Invalid AdminServer Value";
        assert kdcConfig.getRealmConfig() != null: "Invalid Realm Config";
        assert kdcConfig.getRealmConfig().containsKey("ATHENA.MIT.EDU"): "Realm Config Doesn't Have Key1";
        assert kdcConfig.getRealmConfig().containsKey("DEMENTIA.ORG"): "Realm Config Doesn't Have Key2";
        RealmConfig athena = kdcConfig.getRealmConfig().get("ATHENA.MIT.EDU");
        RealmConfig dementia = kdcConfig.getRealmConfig().get("DEMENTIA.ORG");
        assert athena.getDatabaseName().equals("ldap");
        assert athena.getMaxLife().equals("12h 0m 0s");
        assert athena.getMasterKeyType().equals("aes256-cts-hmac-sha1-96");
        assert dementia.getDatabaseName().equals("ldap");
        assert dementia.getMaxLife().equals("10h 0m 0s");
        assert dementia.getMasterKeyType().equals("aes256-cts-hmac-sha1-96");
        assert kdcConfig.getDbModuleConfig().getImaginary().equals("value"): "Invalid DbModule Imaginary Value";
        System.out.println("Completed");
    }
}
