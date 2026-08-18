package com.example.newsagent.dto;

import java.util.List;

public record RagResponse(String answer, List<EvidenceDto> evidence) { }
