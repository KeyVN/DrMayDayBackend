package com.example.drmayday.features.topology.service;

import java.util.List;

import com.example.drmayday.features.topology.dto.CreateRoomRequest;
import com.example.drmayday.features.topology.dto.EditRoomRequest;
import com.example.drmayday.features.topology.dto.RoomResponse;

/**
 * Clinic room management operations for TOPOLOGY_SET_ROOM, TOPOLOGY_GET_LIST_ROOMS,
 * TOPOLOGY_GET_ROOM_DETAIL, TOPOLOGY_EDIT_ROOM, and TOPOLOGY_DELETE_ROOM.
 */
public interface RoomService {

    /**
     * TOPOLOGY_SET_ROOM - Adds a new clinic room under a branch.
     */
    RoomResponse createRoom(CreateRoomRequest req);

    /**
     * TOPOLOGY_GET_LIST_ROOMS - Retrieves all clinic rooms, optionally filtered by branch.
     */
    List<RoomResponse> getListRooms(Long branchId);

    /**
     * TOPOLOGY_GET_ROOM_DETAIL - Retrieves the details of a clinic room by ID.
     */
    RoomResponse getRoomDetails(String id);

    /**
     * TOPOLOGY_EDIT_ROOM - Updates the details of an existing clinic room.
     */
    RoomResponse editRoom(String id, EditRoomRequest req);

    /**
     * TOPOLOGY_DELETE_ROOM - Deletes a clinic room from the system.
     */
    void deleteRoom(String id);
}
