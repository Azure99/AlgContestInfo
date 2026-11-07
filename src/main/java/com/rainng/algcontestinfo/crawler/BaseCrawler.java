package com.rainng.algcontestinfo.crawler;

import com.rainng.algcontestinfo.models.ContestEntity;
import com.rainng.algcontestinfo.util.HttpRequester;
import org.springframework.beans.factory.annotation.Autowired;

import java.io.IOException;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.*;

public class BaseCrawler {
    @Autowired
    private HttpRequester httpRequester;

    public List<ContestEntity> crawl() throws IOException {
        return new ArrayList<>();
    }

    protected String get(String url) throws IOException {
        return httpRequester.get(url);
    }

    protected String get(String url, Map<String, String> headers) throws IOException {
        return httpRequester.get(url, headers);
    }

    protected String post(String url, String data, Map<String, String> headers) throws IOException {
        return httpRequester.post(url, data, headers);
    }

    protected String subStart(String str, String mid) {
        int index = str.indexOf(mid);
        if (index == -1) {
            return null;
        }

        return str.substring(0, index);
    }

    protected String subMid(String str, String start, String end) {
        int startIndex = str.indexOf(start);
        int endIndex = str.indexOf(end, startIndex);

        if (startIndex != -1 && endIndex != -1) {
            return str.substring(startIndex + start.length(), endIndex);
        }

        return null;
    }

    protected String subEnd(String str, String mid) {
        int index = str.lastIndexOf(mid);
        if (index == -1) {
            return null;
        }

        return str.substring(index + mid.length());
    }

    protected Date parseDate(String time, String pattern) {
        String timeZone = TimeZone.getDefault().getID();
        return parseDate(time, pattern, timeZone);
    }

    protected Date parseDate(String time, String pattern, String timeZone) {
        SimpleDateFormat format = new SimpleDateFormat("", Locale.US);
        format.applyPattern(pattern);
        format.setLenient(false);
        format.setTimeZone(TimeZone.getTimeZone(timeZone));

        ParsePosition position = new ParsePosition(0);
        Date date = time == null ? null : format.parse(time, position);
        if (date == null || position.getIndex() != time.length()) {
            throw new IllegalArgumentException("Invalid date '" + time + "' for " + pattern);
        }
        return date;
    }
}
