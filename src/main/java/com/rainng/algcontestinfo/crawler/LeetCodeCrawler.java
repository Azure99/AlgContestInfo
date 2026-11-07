package com.rainng.algcontestinfo.crawler;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rainng.algcontestinfo.models.ContestEntity;
import com.rainng.algcontestinfo.models.ContestStatus;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.*;

@Component
public class LeetCodeCrawler extends BaseCrawler {
    private static final String URL = "https://leetcode.com/graphql";
    private static final String REQUEST_BODY = """
            {
            	"operationName": null,
            	"variables": {},
            	"query": "{\\n  brightTitle\\n  allContests {\\n    containsPremium\\n    title\\n    cardImg\\n    titleSlug\\n    description\\n    startTime\\n    duration\\n    originStartTime\\n    isVirtual\\n    company {\\n      watermark\\n      __typename\\n    }\\n    __typename\\n  }\\n}\\n"
            }\
            """;

    private final Map<String, String> headers = new HashMap<>();

    public LeetCodeCrawler() {
        headers.put("Content-Type", "application/json");
    }

    @Override
    public List<ContestEntity> crawl() throws IOException {
        List<ContestEntity> contestList = new ArrayList<>();

        JsonNode contests = getContestsJson(post(URL, REQUEST_BODY, headers));
        Date now = new Date();
        for (JsonNode contest : contests) {
            ContestEntity contestEntity = parseContest(contest);
            // 竞赛个数太多, 提前过滤
            if (contestEntity.getEndTime().after(now)) {
                contestList.add(contestEntity);
            }
        }

        return contestList;
    }

    private JsonNode getContestsJson(String data) throws IOException {
        JsonNode root = new ObjectMapper().readTree(data);
        if (root.isMissingNode()) {
            throw new IllegalStateException("Empty LeetCode contest response");
        }
        if (root.hasNonNull("errors")) {
            JsonNode errors = root.get("errors");
            if (!errors.isArray()) {
                throw new IllegalStateException("LeetCode GraphQL errors must be an array");
            }
            if (!errors.isEmpty()) {
                throw new IllegalStateException("LeetCode GraphQL response contains errors");
            }
        }
        JsonNode contests = root.path("data").path("allContests");
        if (!contests.isArray()) {
            throw new IllegalStateException("LeetCode data.allContests must be an array");
        }
        return contests;
    }

    private ContestEntity parseContest(JsonNode contest) {
        JsonNode titleSlugNode = contest.path("titleSlug");
        if (!titleSlugNode.isTextual()) {
            throw new IllegalStateException("LeetCode contest titleSlug must be text");
        }
        JsonNode titleNode = contest.path("title");
        if (!titleNode.isTextual()) {
            throw new IllegalStateException("LeetCode contest title must be text");
        }
        JsonNode startTimeNode = contest.path("startTime");
        if (!startTimeNode.isIntegralNumber()) {
            throw new IllegalStateException("LeetCode contest startTime must be integer epoch seconds");
        }
        JsonNode durationNode = contest.path("duration");
        if (!durationNode.isIntegralNumber()) {
            throw new IllegalStateException("LeetCode contest duration must be integer seconds");
        }

        String titleSlug = titleSlugNode.asText();
        String name = titleNode.asText();

        long durationMillis = durationNode.asLong() * 1000;
        Date startTime = new Date(startTimeNode.asLong() * 1000);
        Date endTime = new Date(startTime.getTime() + durationMillis);

        String status = ContestStatus.REGISTER;
        String link = "https://leetcode.com/contest/" + titleSlug;

        return new ContestEntity("LeetCode", name, startTime, endTime, status, false, link);
    }
}
