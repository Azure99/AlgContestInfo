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
public class CodeForcesCrawler extends BaseCrawler {
    private static final String URL = "https://codeforces.com/api/contest.list";

    @Override
    public List<ContestEntity> crawl() throws IOException {
        List<ContestEntity> contestList = new ArrayList<>();

        JsonNode contests = fetchContestsJson();
        for (JsonNode contest : contests) {
            contestList.add(parseContest(contest));
        }

        return contestList;
    }

    private JsonNode fetchContestsJson() throws IOException {
        JsonNode root = new ObjectMapper().readTree(get(URL));
        if (root.isMissingNode()) {
            throw new IllegalStateException("Empty CodeForces contest response");
        }
        JsonNode responseStatus = root.path("status");
        if (!"OK".equals(responseStatus.asText())) {
            throw new IllegalStateException("CodeForces API status is not OK: " + responseStatus.asText());
        }
        JsonNode contests = root.path("result");
        if (!contests.isArray()) {
            throw new IllegalStateException("CodeForces result must be an array");
        }
        return contests;
    }

    private ContestEntity parseContest(JsonNode contest) {
        JsonNode idNode = contest.path("id");
        if (!idNode.isIntegralNumber()) {
            throw new IllegalStateException("CodeForces contest id must be an integer");
        }
        JsonNode nameNode = contest.path("name");
        if (!nameNode.isTextual()) {
            throw new IllegalStateException("CodeForces contest name must be text");
        }
        JsonNode startTimeNode = contest.path("startTimeSeconds");
        if (!startTimeNode.isIntegralNumber()) {
            throw new IllegalStateException("CodeForces contest startTimeSeconds must be an integer");
        }
        JsonNode durationNode = contest.path("durationSeconds");
        if (!durationNode.isIntegralNumber()) {
            throw new IllegalStateException("CodeForces contest durationSeconds must be an integer");
        }
        JsonNode phaseNode = contest.path("phase");
        if (!phaseNode.isTextual()) {
            throw new IllegalStateException("CodeForces contest phase must be text");
        }

        String id = idNode.asText();
        String link = "https://codeforces.com/contest/" + id;
        String name = nameNode.asText();

        Date startTime = new Date(startTimeNode.asLong() * 1000);
        long durationSeconds = durationNode.asLong();
        Date endTime = new Date(startTime.getTime() + durationSeconds * 1000);

        String phase = phaseNode.asText();
        boolean register = "BEFORE".equals(phase);

        String status = ContestStatus.PUBLIC;
        if (register) {
            status = ContestStatus.REGISTER;
        }

        return new ContestEntity("CodeForces", name, startTime, endTime, status, link);
    }
}
