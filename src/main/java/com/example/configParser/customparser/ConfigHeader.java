package com.example.configParser.customparser;

import com.example.configParser.customparser.annotations.ElementValue;
import com.example.configParser.customparser.utils.Constants;
import com.example.configParser.customparser.utils.Utils;
import lombok.Data;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.*;

@Data
public class ConfigHeader {
    private String name;
    private String fieldName;
    private Field field;

    /**
     * - when ConfigHeader is nested, this represents the value type of the Map - nested ones must be Map
     * - when ConfigHeader is simple, this represents the config itself
     */
    private Class<?> headerClass;

    /**
     * headerClassInstance is not necessarily an instance of headerClass
     *   - when the ConfigHeader is nested, then it's a map and headerClassInstance is an instance of Map
     *   - when the ConfigHeader is simple, then it's an instance of headerClass
     */
    private Object headerClassInstance;

    private List<String> comments;
    private List<? extends Section> innerConfigs;
    private boolean isSimple;

    public ConfigHeader(String name, String fieldName, Class<?> headerClass, Field field, boolean isSimple) {
        this.name = name;
        this.fieldName = fieldName;
        this.field = field;
        this.headerClass = headerClass;
        this.innerConfigs = new ArrayList<>();
        this.comments = new ArrayList<>();
        this.isSimple = isSimple;
    }

    public void buildSections() {
        Field[] fields = this.headerClass.getDeclaredFields();
        List<SimpleSection> configs = new ArrayList<>();
        for (Field f : fields) {
            if (f.isAnnotationPresent(ElementValue.class)) {
                ElementValue eValue = f.getAnnotation(ElementValue.class);
                SimpleSection innerConfig = new SimpleSection(eValue.value(), f.getName(), f);
                configs.add(innerConfig);
            }
        }
        if (this.isSimple()) {
            this.innerConfigs = configs;
            return;
        }
        List<NestedSection> nestedConfig = new ArrayList<>();
        NestedSection nestedSection = new NestedSection(configs);
        nestedConfig.add(nestedSection);
        this.innerConfigs = nestedConfig;
    }

    public Object buildHeaderClassInstance() throws Exception {
        Class<?> hClass = this.getHeaderClass();
        try {
            Constructor<?> constructor = hClass.getConstructor();
            return constructor.newInstance();
        } catch(Exception ex) {
            throw ex;
        }
    }

    public void instantiateSimpleHeader() throws Exception {
        this.setHeaderClassInstance(this.buildHeaderClassInstance());
    }

    public void instantiateNestedHeader() {
        this.setHeaderClassInstance(new HashMap<>());
    }

    public void setInnerSection(String methodName, String value) throws Exception {
        Method m = this.getHeaderClass().getMethod(methodName, String.class);
        m.invoke(this.getHeaderClassInstance(), value);
    }

    public Optional<Section> findInnerSectionByName(String key, Object simpleSections) {
        for (SimpleSection innerSection: (List<SimpleSection>) simpleSections) {
            if (innerSection.getName().equals(key)) {
                return Optional.of(innerSection);
            }
        }
        return Optional.empty();
    }

    /**
     * {
     *   "kdc": "/var/kdc/log",
     *   "admin_server": "/var/kdc/adminserver",
     *   "COMMENT_LINE_KEY_CONSTANT": []
     * }
     */
    public void handleSimpleHeader(Map<String, Object> parsedData) throws Exception {
        for (String key: parsedData.keySet()) {
            if (key.equals(Constants.COMMENT_LINE_KEY_CONSTANT)) {
                // do something
                continue;
            }
            Optional<Section> iSection = this.findInnerSectionByName(key, this.innerConfigs);
            if (iSection.isPresent()) {
                SimpleSection section = (SimpleSection) iSection.get();
                // make this OOP - ie, define in the abstract class and let it handle
                String methodName = "set" + Utils.capitalize(section.getFieldName());
                this.setInnerSection(methodName, (String) parsedData.get(key));
            }
        }
    }

    /**
     * {
     *   "ATHENA.MIT.EDU": {
     *     "database_name": "ldap",
     *     "max_key_life": "12h 0m 0s",
     *     "master_key_type": "aes256-cts-hmac-sha1-96",
     *     "COMMENT_LINE_KEY_CONSTANT": []
     *   },
     *   "DEMENTIA.ORG": {
     *     "database_name": "ldap",
     *     "max_key_life": "12h 0m 0s",
     *     "master_key_type": "aes256-cts-hmac-sha1-96",
     *     "COMMENT_LINE_KEY_CONSTANT": []
     *   }
     */
    public void handleNestedHeader(Map<String, Object> parsedData) throws Exception {
        NestedSection section = (NestedSection) this.innerConfigs.get(0);
        List<SimpleSection> simpleSectionTemplate = section.getSimpleSectionTemplate();
        Method putMethod = Map.class.getMethod("put", Object.class, Object.class);
        for (String key: parsedData.keySet()) {
            Map<String, Object> innerParsedData = (Map<String, Object>) parsedData.get(key);
            List<SimpleSection> newSimpleSection = new ArrayList<>(simpleSectionTemplate);
            Object headerClassInstance = this.buildHeaderClassInstance();
            for (String innerKey: innerParsedData.keySet()) {
                if (innerKey.equals(Constants.COMMENT_LINE_KEY_CONSTANT)) {
                    //
                    continue;
                }
                Optional<Section> iSection = this.findInnerSectionByName(innerKey, newSimpleSection);
                if (iSection.isPresent()) {
                    SimpleSection innerSection = (SimpleSection) iSection.get();
                    String methodName = "set" + Utils.capitalize(innerSection.getFieldName());
                    Method m = this.getHeaderClass().getMethod(methodName, String.class);
                    m.invoke(headerClassInstance, (String) innerParsedData.get(innerKey));
                }
            }
            putMethod.invoke(this.getHeaderClassInstance(), key, headerClassInstance);
        }
    }
}
