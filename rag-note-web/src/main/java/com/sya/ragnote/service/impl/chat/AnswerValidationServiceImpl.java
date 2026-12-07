package com.sya.ragnote.service.impl.chat;

import com.sya.ragnote.dto.chat.*;
import com.sya.ragnote.dto.note.NoteEvidence;
import com.sya.ragnote.enums.chat.AnswerStatus;
import com.sya.ragnote.service.chat.AnswerValidationService;
import com.sya.ragnote.service.note.NoteSearchService;

import org.springframework.stereotype.Service;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;

/**
 * 笔记回答校验实现：解析模型约定的 JSON，核对证据编号、正文引用与结构限制。
 *
 * <p>先复查来源归属及存续；来源有效但模型格式或引用不合格时，返回固定提示与检索证据。
 * 模型声明证据不足时返回对应状态，供客户端区分结果。
 */
@Service
public class AnswerValidationServiceImpl implements AnswerValidationService {
    private static final String FALLBACK = "无法生成通过引用校验的回答，请查看检索到的相关片段。";
    private static final String INSUFFICIENT = "现有笔记片段不足以回答该问题，以下仅为检索到的相关片段。";
    private static final Pattern CITATION = Pattern.compile("\\[S([^\\]\\r\\n]+)\\]");
    private final NoteSearchService search;
    private final JsonMapper mapper =
            JsonMapper.builder().enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();

    /** 注入笔记检索服务，用于回答返回前复查证据来源。 */
    public AnswerValidationServiceImpl(NoteSearchService search) {
        this.search = search;
    }

    /**
     * 复查证据后验证输出长度、JSON 字段、来源编号和正文标记的一致性。
     * 格式错误降级为仅展示证据，来源复查产生的业务异常向上层传播。
     */
    @Override
    public ValidatedAnswer validate(long ownerId, List<NoteEvidence> evidence, String raw) {
        // 正常答案和降级结果都会带来源，先统一复查这些片段的访问权限。
        search.validateEvidence(ownerId, evidence);
        var fallback = new ValidatedAnswer(FALLBACK, AnswerStatus.EVIDENCE_ONLY, evidence);
        if (raw == null
                || raw.length() > 65536
                || raw.getBytes(StandardCharsets.UTF_8).length > 65536) {
            return fallback;
        }
        String json = raw.strip().replace("\r\n", "\n");
        if (json.startsWith("```json\n") && json.endsWith("\n```")) {
            json = json.substring(8, json.length() - 4).strip();
        } else if (json.startsWith("```\n") && json.endsWith("\n```")) {
            json = json.substring(4, json.length() - 4).strip();
        }
        try {
            var tree = mapper.readTree(json);
            if (!tree.isObject()
                    || tree.size() != 3
                    || !tree.has("answer")
                    || !tree.has("citedSourceIds")
                    || !tree.has("insufficientEvidence")) {
                return fallback;
            }
            var answer = tree.get("answer");
            var cited = tree.get("citedSourceIds");
            var insufficient = tree.get("insufficientEvidence");
            if (!answer.isString()
                    || answer.asString().length() > 8000
                    || !cited.isArray()
                    || cited.size() > 6
                    || !insufficient.isBoolean()) {
                return fallback;
            }
            var ids = new LinkedHashSet<String>();
            for (var item : cited) {
                if (!item.isString() || !ids.add(item.asString())) {
                    return fallback;
                }
            }
            if (insufficient.asBoolean()) {
                return new ValidatedAnswer(INSUFFICIENT, AnswerStatus.NO_EVIDENCE, evidence);
            }
            var validIds = new HashSet<String>();
            for (int i = 1; i <= evidence.size(); i++) {
                validIds.add("S" + i);
            }
            if (ids.isEmpty() || !validIds.containsAll(ids) || answer.asString().isBlank()) {
                return fallback;
            }
            // 正文里的 [S1] 等标记必须与模型单独返回的引用列表一致。
            var markers = new LinkedHashSet<String>();
            var matcher = CITATION.matcher(answer.asString());
            while (matcher.find()) {
                markers.add("S" + matcher.group(1));
            }
            if (!ids.equals(markers)) {
                return fallback;
            }
            return new ValidatedAnswer(answer.asString(), AnswerStatus.ANSWERED, evidence);
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }
}
