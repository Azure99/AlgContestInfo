package com.rainng.algcontestinfo.crawler;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rainng.algcontestinfo.models.ContestEntity;
import com.rainng.algcontestinfo.models.ContestStatus;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;

@Component
public class LuoGuCrawler extends BaseCrawler {
    private static final String URL = "https://www.luogu.com.cn/contest/list";
    // 实测默认请求头会达到 20 次重定向上限；现有请求头可取得有效赛事列表 HTML，故保留。
    private static final Map<String, String> HEADERS = Map.of(
            "User-Agent", "curl/7.88.1",
            "Accept", "application/json"
    );

    @Override
    public List<ContestEntity> crawl() throws IOException {
        Element context = Jsoup.parse(get(URL, HEADERS)).selectFirst("script#lentille-context");
        if (context == null) {
            throw new IllegalStateException("Missing LuoGu contest context");
        }
        JsonNode root = new ObjectMapper().readTree(context.data());
        if (root.isMissingNode()) {
            throw new IllegalStateException("Empty LuoGu contest context");
        }
        if (!"contest.list".equals(root.path("template").asText())) {
            throw new IllegalStateException("LuoGu page template is not contest.list");
        }
        JsonNode responseStatus = root.path("status");
        if (responseStatus.asInt() != 200) {
            throw new IllegalStateException("LuoGu contest response status is not 200: " + responseStatus.asText());
        }
        JsonNode contests = root.path("data").path("contests").path("result");
        if (!contests.isArray()) {
            throw new IllegalStateException("LuoGu data.contests.result must be an array");
        }
        return parseContests(contests);
    }

    private List<ContestEntity> parseContests(JsonNode contests) {
        List<ContestEntity> contestList = new ArrayList<>();
        for (JsonNode contest : contests) {
            contestList.add(parseContest(contest));
        }

        return contestList;
    }

    private ContestEntity parseContest(JsonNode contest) {
        JsonNode nameNode = contest.path("name");
        if (!nameNode.isTextual()) {
            throw new IllegalStateException("LuoGu contest name must be text");
        }
        JsonNode idNode = contest.path("id");
        if (!idNode.isIntegralNumber()) {
            throw new IllegalStateException("LuoGu contest id must be an integer");
        }
        JsonNode startTimeNode = contest.path("startTime");
        if (!startTimeNode.isIntegralNumber()) {
            throw new IllegalStateException("LuoGu contest startTime must be integer epoch seconds");
        }
        JsonNode endTimeNode = contest.path("endTime");
        if (!endTimeNode.isIntegralNumber()) {
            throw new IllegalStateException("LuoGu contest endTime must be integer epoch seconds");
        }
        JsonNode methodNode = contest.path("method");
        if (!methodNode.isIntegralNumber()) {
            throw new IllegalStateException("LuoGu contest method must be an integer");
        }

        String name = nameNode.asText();
        Date startTime = new Date(startTimeNode.asLong() * 1000);
        Date endTime = new Date(endTimeNode.asLong() * 1000);
        String status = ContestStatus.REGISTER;
        // 洛谷 method=2 表示 ICPC；其他 method 沿用本项目原有的 OI 分类规则。
        boolean oiContest = methodNode.asInt() != 2;
        String link = "https://www.luogu.com.cn/contest/" + idNode.asText();

        return new ContestEntity("LuoGu", name, startTime, endTime, status, oiContest, link);
    }
}
