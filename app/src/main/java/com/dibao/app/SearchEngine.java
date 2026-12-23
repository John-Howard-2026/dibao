package com.dibao.app;

public class SearchEngine {

    private String name;
    private String urlTemplate;
    private String keyword;
    private boolean isDefault;

    public SearchEngine(String name, String urlTemplate, String keyword, boolean isDefault) {
        this.name = name;
        this.urlTemplate = urlTemplate;
        this.keyword = keyword == null ? "" : keyword;
        this.isDefault = isDefault;
    }

    public String getName() { return name; }

    public void setName(String name) { this.name = name; }

    public String getUrlTemplate() { return urlTemplate; }

    public void setUrlTemplate(String urlTemplate) { this.urlTemplate = urlTemplate; }

    public String getKeyword() { return keyword; }

    public void setKeyword(String keyword) { this.keyword = keyword == null ? "" : keyword; }

    public boolean isDefault() { return isDefault; }

    public void setDefault(boolean isDefault) { this.isDefault = isDefault; }
}
