package com.rainng.algcontestinfo.crawler;

import com.rainng.algcontestinfo.models.ContestEntity;
import com.rainng.algcontestinfo.models.ContestStatus;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class AtCoderCrawler extends BaseCrawler {
    private static final String URL = "https://atcoder.jp/contests/?lang=en";
    private static final Pattern CONTEST_PATH = Pattern.compile("/contests/((?:abc|arc|agc|ahc|awc)\\d+)");
    private static final Pattern DURATION = Pattern.compile("(\\d+):([0-5]\\d)");
    private static final DateTimeFormatter START_TIME = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ssZ")
            .withResolverStyle(ResolverStyle.STRICT);

    @Override
    public List<ContestEntity> crawl() throws IOException {
        Document document = Jsoup.parse(get(URL));
        Element mainContainer = document.getElementById("main-container");
        if (mainContainer == null) {
            throw new IllegalStateException("Missing AtCoder main-container");
        }
        Elements sections = mainContainer.select("#contest-table-action, #contest-table-upcoming, #contest-table-daily, "
                + "#contest-table-permanent, #contest-table-recent");
        if (sections.isEmpty()) {
            throw new IllegalStateException("Missing AtCoder contest sections");
        }

        Instant now = Instant.now();
        Map<String, ContestEntity> contestsById = new LinkedHashMap<>();
        for (Element section : sections) {
            // 未收录的 Permanent/Recent 分区也必须有完整表结构，才能视为有效列表页。
            if (section.selectFirst("table thead") == null) {
                throw new IllegalStateException("Missing AtCoder table header in section: " + section.id());
            }
            if (section.selectFirst("table tbody") == null) {
                throw new IllegalStateException("Missing AtCoder table body in section: " + section.id());
            }
            if (section.id().equals("contest-table-permanent") || section.id().equals("contest-table-recent")) {
                continue;
            }
            for (Element row : section.select("tbody tr")) {
                Elements cells = row.select("td");
                if (cells.size() != 4) {
                    throw new IllegalStateException("Expected four AtCoder contest columns in section: " + section.id());
                }

                Element startTimeCell = cells.get(0);
                Element titleCell = cells.get(1);
                Element durationCell = cells.get(2);
                Element titleLink = titleCell.selectFirst("a[href^=/contests/]");
                if (titleLink == null) {
                    throw new IllegalStateException("Missing AtCoder contest title link in section: " + section.id());
                }
                String contestName = titleLink.text();
                if (contestName.isBlank()) {
                    throw new IllegalStateException("Blank AtCoder contest title in section: " + section.id());
                }

                Matcher contestPathMatcher = CONTEST_PATH.matcher(titleLink.attr("href"));
                if (!contestPathMatcher.matches()) {
                    // 其他系列只检查行结构和标题，不解析其比赛时间。
                    continue;
                }
                String contestId = contestPathMatcher.group(1);

                Element startTimeElement = startTimeCell.selectFirst("time");
                if (startTimeElement == null) {
                    throw new IllegalStateException("Missing AtCoder start time for contest: " + contestId);
                }
                Matcher durationMatcher = DURATION.matcher(durationCell.text());
                if (!durationMatcher.matches()) {
                    throw new IllegalStateException("Expected AtCoder duration H+:MM for contest: " + contestId);
                }

                Instant startTime = OffsetDateTime.parse(startTimeElement.text(), START_TIME).toInstant();
                long durationHours = Long.parseLong(durationMatcher.group(1));
                long durationMinutes = Long.parseLong(durationMatcher.group(2));
                long durationSeconds = durationHours * 3600 + durationMinutes * 60;
                Instant endTime = startTime.plusSeconds(durationSeconds);
                if (!endTime.isAfter(now)) {
                    continue;
                }

                // 构造函数会按起止时间更新 status；REGISTER 只是尚未开始时的初始状态。
                String initialStatus = ContestStatus.REGISTER;
                // 沿用本项目的 ACM 分类，不将这些 AtCoder 赛事归入 OI。
                boolean oiContest = false;
                String contestLink = "https://atcoder.jp/contests/" + contestId;
                ContestEntity contest = new ContestEntity(
                        "AtCoder",
                        contestName,
                        Date.from(startTime),
                        Date.from(endTime),
                        initialStatus,
                        oiContest,
                        contestLink
                );
                // 跨分区重复的赛事仍须先完成解析，保留首次出现的有效记录和顺序。
                contestsById.putIfAbsent(contestId, contest);
            }
        }
        return new ArrayList<>(contestsById.values());
    }
}
