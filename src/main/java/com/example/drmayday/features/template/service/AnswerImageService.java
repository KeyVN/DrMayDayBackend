package com.example.drmayday.features.template.service;

import com.example.drmayday.features.template.dto.AnswerImageLinkResponse;
import com.example.drmayday.features.template.dto.LinkAnswerImageRequest;

import java.util.List;

public interface AnswerImageService {

    AnswerImageLinkResponse linkAnswerImage(LinkAnswerImageRequest request);

    List<AnswerImageLinkResponse> getAnswerImages(String medicalRecordId, String questionId);

    void unlinkAnswerImage(String answerImageId);
}
