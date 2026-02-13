package com.booking.exception;

public class RoomNotAvailableException extends RuntimeException {

    public RoomNotAvailableException(String roomId) {
        super("Room is not available for the requested period: " + roomId);
    }
}
