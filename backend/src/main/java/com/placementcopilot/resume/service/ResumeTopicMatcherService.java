package com.placementcopilot.resume.service;

import com.placementcopilot.domain.entity.DomainTopic;
import com.placementcopilot.domain.entity.SyllabusVersion;
import com.placementcopilot.domain.repository.DomainTopicRepository;
import com.placementcopilot.domain.service.DomainCatalogService;
import com.placementcopilot.resume.dto.ResumeJdMatchDto;
import com.placementcopilot.resume.dto.SkillGapTopicMatchDto;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class ResumeTopicMatcherService {

    private static final Pattern TOKEN_PATTERN = Pattern.compile("[a-zA-Z0-9+.#]{2,}");
    private static final Set<String> STOP_WORDS = Set.of(
            "and", "for", "with", "the", "basic", "basics", "experience", "knowledge",
            "skills", "using", "missing", "weak", "lack", "strong", "fundamentals", "core"
    );

    private final DomainCatalogService domainCatalogService;
    private final DomainTopicRepository domainTopicRepository;

    public ResumeTopicMatcherService(
            DomainCatalogService domainCatalogService,
            DomainTopicRepository domainTopicRepository
    ) {
        this.domainCatalogService = domainCatalogService;
        this.domainTopicRepository = domainTopicRepository;
    }

    @Transactional(readOnly = true)
    public Map<String, ResumeJdMatchDto.RecommendedSyllabusTopicDto> loadPublishedTopicsBySlug() {
        Optional<SyllabusVersion> publishedOpt = domainCatalogService.findPublishedVersion();
        if (publishedOpt.isEmpty()) {
            return Map.of();
        }
        List<DomainTopic> mappings = domainTopicRepository.findAllByVersionWithDomainAndTopic(publishedOpt.get().getId());
        Map<String, ResumeJdMatchDto.RecommendedSyllabusTopicDto> bySlug = new LinkedHashMap<>();
        for (DomainTopic dt : mappings) {
            if (!dt.getTopic().isActive() || !dt.getDomain().isActive()) {
                continue;
            }
            String slugKey = dt.getTopic().getSlug().toLowerCase(Locale.ROOT);
            bySlug.putIfAbsent(slugKey, new ResumeJdMatchDto.RecommendedSyllabusTopicDto(
                    dt.getTopic().getId(),
                    dt.getTopic().getSlug(),
                    dt.getTopic().getTitle(),
                    dt.getDomain().getName()
            ));
        }
        return bySlug;
    }

    public List<SkillGapTopicMatchDto> matchSkillGapsToTopics(
            Collection<String> skillGaps,
            Map<String, ResumeJdMatchDto.RecommendedSyllabusTopicDto> catalogBySlug
    ) {
        if (skillGaps == null || skillGaps.isEmpty() || catalogBySlug == null || catalogBySlug.isEmpty()) {
            return List.of();
        }
        List<SkillGapTopicMatchDto> matches = new ArrayList<>();
        Set<String> seenPairs = new LinkedHashSet<>();

        for (String rawGap : skillGaps) {
            if (!StringUtils.hasText(rawGap)) {
                continue;
            }
            ResumeJdMatchDto.RecommendedSyllabusTopicDto bestTopic = findBestMatchingTopic(rawGap, catalogBySlug.values());
            if (bestTopic != null) {
                String key = rawGap.trim().toLowerCase(Locale.ROOT) + "|" + bestTopic.topicId();
                if (seenPairs.add(key)) {
                    matches.add(new SkillGapTopicMatchDto(
                            rawGap.trim(),
                            bestTopic.topicId(),
                            bestTopic.slug(),
                            bestTopic.title(),
                            bestTopic.domainName()
                    ));
                }
            }
        }
        return matches;
    }

    public List<ResumeJdMatchDto.RecommendedSyllabusTopicDto> deduplicateTopics(
            Collection<SkillGapTopicMatchDto> gapMatches,
            int limit
    ) {
        if (gapMatches == null || gapMatches.isEmpty()) {
            return List.of();
        }
        Map<UUID, ResumeJdMatchDto.RecommendedSyllabusTopicDto> unique = new LinkedHashMap<>();
        for (SkillGapTopicMatchDto gm : gapMatches) {
            unique.putIfAbsent(gm.topicId(), new ResumeJdMatchDto.RecommendedSyllabusTopicDto(
                    gm.topicId(),
                    gm.topicSlug(),
                    gm.topicTitle(),
                    gm.domainName()
            ));
            if (unique.size() >= limit) {
                break;
            }
        }
        return new ArrayList<>(unique.values());
    }

    private ResumeJdMatchDto.RecommendedSyllabusTopicDto findBestMatchingTopic(
            String rawPhrase,
            Collection<ResumeJdMatchDto.RecommendedSyllabusTopicDto> topics
    ) {
        String normalized = rawPhrase.toLowerCase(Locale.ROOT).trim();
        Set<String> gapTokens = extractTokens(normalized);
        ResumeJdMatchDto.RecommendedSyllabusTopicDto bestTopic = null;
        int bestScore = 0;

        for (ResumeJdMatchDto.RecommendedSyllabusTopicDto topic : topics) {
            String titleLower = topic.title().toLowerCase(Locale.ROOT);
            String slugLower = topic.slug().toLowerCase(Locale.ROOT);
            int score = 0;

            if (titleLower.contains(normalized) || slugLower.contains(normalized.replace(' ', '-'))) {
                score += 10;
            }
            Set<String> topicTokens = extractTokens(titleLower + " " + slugLower.replace('-', ' '));
            for (String tok : gapTokens) {
                if (topicTokens.contains(tok)) {
                    score += 3;
                } else {
                    for (String tTok : topicTokens) {
                        if (tok.length() >= 4 && (tTok.contains(tok) || tok.contains(tTok))) {
                            score += 2;
                            break;
                        }
                    }
                }
            }
            if (score > bestScore) {
                bestScore = score;
                bestTopic = topic;
            }
        }
        return bestScore >= 2 ? bestTopic : null;
    }

    private Set<String> extractTokens(String text) {
        Set<String> tokens = new LinkedHashSet<>();
        Matcher matcher = TOKEN_PATTERN.matcher(text);
        while (matcher.find()) {
            String tok = matcher.group();
            if (!STOP_WORDS.contains(tok)) {
                tokens.add(tok);
            }
        }
        return tokens;
    }
}
