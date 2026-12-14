package com.example.myapplication;

import java.util.ArrayList;

public interface IUserCallback {
    default void onUserReceived(Users user) {
    }

    default void onUsersReceived(ArrayList<Users> users) {
    }

    default void onOperationComplete(boolean success, String message) {
    }
}
