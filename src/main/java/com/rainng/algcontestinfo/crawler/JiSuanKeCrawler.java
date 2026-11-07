package com.rainng.algcontestinfo.crawler;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rainng.algcontestinfo.models.ContestEntity;
import com.rainng.algcontestinfo.models.ContestStatus;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@Component
public class JiSuanKeCrawler extends BaseCrawler {
    private static final String URL = "https://www.jisuanke.com/api/contests?page=1";

    @Override
    public List<ContestEntity> crawl() throws IOException {
        JsonNode response = new ObjectMapper().readTree(get(URL));
        if (response.isMissingNode()) {
            throw new IllegalStateException("Empty JiSuanKe contest response");
        }
        List<ContestEntity> contestList = new ArrayList<>();
        for (String section : List.of("present", "upcoming", "past")) {
            JsonNode contests = response.path(section).path("contests");
            if (!contests.isArray()) {
                throw new IllegalStateException("JiSuanKe " + section + ".contests must be an array");
            }
            for (JsonNode contestNode : contests) {
                contestList.add(parseContest(contestNode));
            }
        }

        return contestList;
    }

    private ContestEntity parseContest(JsonNode contestNode) {
        JsonNode titleNode = contestNode.path("title");
        if (!titleNode.isTextual()) {
            throw new IllegalStateException("JiSuanKe contest title must be text");
        }
        JsonNode startTimeNode = contestNode.path("startTime");
        if (!startTimeNode.isTextual()) {
            throw new IllegalStateException("JiSuanKe contest startTime must be text");
        }
        JsonNode ruleNode = contestNode.path("rule");
        if (!ruleNode.isTextual()) {
            throw new IllegalStateException("JiSuanKe contest rule must be text");
        }
        JsonNode durationNode = contestNode.path("duration");
        if (!durationNode.isIntegralNumber()) {
            throw new IllegalStateException("JiSuanKe contest duration must be integer minutes");
        }
        JsonNode idNode = contestNode.path("contestId");
        if (!idNode.isIntegralNumber()) {
            throw new IllegalStateException("JiSuanKe contest contestId must be an integer");
        }

        String name = titleNode.asText();
        Date startTime = parseDate(startTimeNode.asText(), "yyyy-MM-dd HH:mm:ss", "Asia/Shanghai");
        int durationMinutes = durationNode.asInt();
        Date endTime = Date.from(startTime.toInstant().plusSeconds(durationMinutes * 60L));
        String status = ContestStatus.REGISTER;
        boolean oiContest = ruleNode.asText().equals("IOI");
        String link = "https://www.jisuanke.com/contest/" + idNode.asText();
        return new ContestEntity("JiSuanKe", name, startTime, endTime, status, oiContest, link);
    }
}
