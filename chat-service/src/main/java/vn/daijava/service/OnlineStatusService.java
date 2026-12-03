package vn.daijava.service;

import vn.daijava.controller.response.UserResponse;

import java.util.List;

public interface OnlineStatusService {

    void userConnected(String username);

    void userDisconnected(String username);

    boolean isUserOnline(String username);

    List<UserResponse> getOnlineUsers();
}
