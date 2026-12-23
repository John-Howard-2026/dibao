package com.dibao.app;

public class Bookmark {

    private final String url;
    private String title;
    private long time;

    public Bookmark(String url, String title, long time) {
        this.url = url;
        this.title = title;
        this.time = time;
    }

    public String getUrl() { return url; }

    public String getTitle() { return title; }

    public void setTitle(String title) { this.title = title; }

    public long getTime() { return time; }

    public void setTime(long time) { this.time = time; }
}
