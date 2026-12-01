package com.example.drmayday.features.lesion.service;

import com.example.drmayday.features.lesion.dto.CreateLesionEpisodeRequest;
import com.example.drmayday.features.lesion.dto.LesionEpisodeResponse;
import com.example.drmayday.features.lesion.dto.UpdateLesionEpisodeRequest;

import java.util.List;

public interface LesionEpisodeService {

    /** LESION_CREATE_LESION_EPISODE - Creates an episode using the authenticated person's identity. */
    LesionEpisodeResponse createLesionEpisode(CreateLesionEpisodeRequest req);

    /** LESION_GET_MY_LESION_EPISODES - Lists episodes for the caller, optionally scoped to a chronic record. */
    List<LesionEpisodeResponse> getMyLesionEpisodes(String chronicRecordId);

    /** LESION_GET_LESION_EPISODE - Returns one episode after ownership authorization. */
    LesionEpisodeResponse getLesionEpisode(String lesionEpisodeId);

    /** LESION_EDIT_LESION_EPISODE - Updates supplied episode fields without changing ownership or record links. */
    LesionEpisodeResponse editLesionEpisode(String lesionEpisodeId, UpdateLesionEpisodeRequest req);

    /** LESION_DELETE_LESION_EPISODE - Deletes an episode only when it has no locations or photos. */
    void deleteLesionEpisode(String lesionEpisodeId);
}
