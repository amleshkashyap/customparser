package com.example.configParser.customparser;

import com.example.configParser.customparser.annotations.ElementHeader;
import com.example.configParser.customparser.annotations.ElementPropertySource;
import com.example.configParser.customparser.data.KdcConfig;
import lombok.Data;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.URL;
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
        OPENHEADER,
        CLOSEDHEADER,
        OPENSECTION,
    }

    private static final String COMMENT_LINE_KEY_CONSTANT = "COMMENT_LINE_KEY_CONSTANT";

    private States state = States.CLOSEDHEADER;

    public static <T> Config newInstance(Class<T> sourceClass) throws Exception {
        Config config = new Config();
        config.setSourceClass(sourceClass);
        Constructor<?> constructor = sourceClass.getConstructor();
        config.setSourceClassInstance(constructor.newInstance());
        if (sourceClass.isAnnotationPresent(ElementPropertySource.class)) {
            ElementPropertySource propertySource = sourceClass.getAnnotation(ElementPropertySource.class);
            // URL url = Config.class.getClassLoader().getResource("/" + propertySource.value());
            config.setSourceFile(propertySource.value().split("classpath:")[1]);
        }
        Field[] fields = sourceClass.getDeclaredFields();
        for (Field f: fields) {
            if (f.isAnnotationPresent(ElementHeader.class)) {
                ElementHeader eHeader = f.getAnnotation(ElementHeader.class);
                Class<?> headerClass = f.getType();
                ConfigHeader ch = new ConfigHeader(eHeader.value(), f.getName(), headerClass, f);
                ch.buildInnerConfigs();
                config.configHeaders.add(ch);
            }
        }
        return config;
    }

    public Config() {
        this.configHeaders = new ArrayList<>();
    }

    public Object unmarshal() throws Exception {
        Map<String, Object> parsedData = this.parse(this.sourceFile);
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

    public Optional<InnerConfig> findInnerConfigByName(ConfigHeader configHeader, String key) {
        for (InnerConfig innerConfig: configHeader.getInnerConfigs()) {
            if (innerConfig.getName().equals(key)) {
                return Optional.of(innerConfig);
            }
        }
        return Optional.empty();
    }

    public void mapParsedDataToConfig(Map<String, Object> parsedData) throws Exception {
        for (String header: parsedData.keySet()) {
            if (header.equals(COMMENT_LINE_KEY_CONSTANT)) {
                // do something
            } else {
                Optional<ConfigHeader> cHeader = this.findConfigHeaderByName(header);
                if (cHeader.isPresent()) {
                    ConfigHeader configHeader = cHeader.get();
                    Class<?> hClass = configHeader.getHeaderClass();
                    try {
                        Constructor<?> constructor = hClass.getConstructor();
                        configHeader.setHeaderClassInstance(constructor.newInstance());
                    } catch(Exception ex) {
                        //
                    }
                    String headerMethodName = "set" + this.capitalize(configHeader.getFieldName());
                    Method headerMethod = this.sourceClass.getMethod(headerMethodName, configHeader.getHeaderClass());
                    headerMethod.invoke(this.sourceClassInstance, configHeader.getHeaderClassInstance());
                    Map<String, Object> innerParsedData = (Map<String, Object>) parsedData.get(header);
                    for (String key: innerParsedData.keySet()) {
                        if (key.equals(COMMENT_LINE_KEY_CONSTANT)) {
                            // do something
                        } else {
                            Optional<InnerConfig> iConfig = this.findInnerConfigByName(configHeader, key);
                            if (iConfig.isPresent()) {
                                InnerConfig innerConfig = iConfig.get();
                                String value = (String) innerParsedData.get(key);
                                String methodName = "set" + this.capitalize(innerConfig.getFieldName());
                                Method m = configHeader.getHeaderClass().getMethod(methodName, String.class);
                                m.invoke(configHeader.getHeaderClassInstance(), value);
                            }
                        }
                    }
                }
            }
        }
    }

    public String capitalize(String key) {
        StringBuilder sb = new StringBuilder(key);
        sb.setCharAt(0, Character.toUpperCase(key.charAt(0)));
        return sb.toString();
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
                            results.put(header, this.parseInnerSection(reader));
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
                        results.put(header, this.parseInnerSection(reader));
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
    public Map<String, Object> parseInnerSection(BufferedReader reader) throws IOException {
        Map<String, Object> result = new HashMap<>();
        String line;
        List<String> comments = new ArrayList<>();
        while((line = reader.readLine()) != null) {
            line.trim();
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
        return result;
    }

    public static void main(String[] args) throws Exception {
        Config config = Config.newInstance(KdcConfig.class);
        KdcConfig kdcConfig = (KdcConfig) config.unmarshal();
        assert kdcConfig.getDefaultConfig().getPorts().equals("700,900");
        assert kdcConfig.getDefaultConfig().getAddress().equals("localhost");
        assert kdcConfig.getLoggingConfig().getKdc().equals("/var/kdc/log");
        assert kdcConfig.getLoggingConfig().getAdminServer().equals("/var/kdc/adminserver");
        System.out.println(kdcConfig);
        System.out.println("Completed");
    }
}
