package com.example.myapplication;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;

import android.util.Log;

import java.util.ArrayList;

public class UserDAO {
    private static final String COLLECTION = "Users";
    private static final String TAG = "UserDAODebug";
    private final FirebaseFirestore db;
    private ListenerRegistration registration;

    public UserDAO() {
        db = FirebaseFirestore.getInstance();
    }

    public void createUser(Users user, IUserCallback callback) {
        db.collection(COLLECTION).document(user.getUid()).set(user)
                .addOnSuccessListener(unused -> callback.onOperationComplete(true, "Profile saved"))
                .addOnFailureListener(e -> callback.onOperationComplete(false, "Failed to save profile"));
    }

    public void readUser(String uid, IUserCallback callback) {
        db.collection(COLLECTION).document(uid).get()
                .addOnSuccessListener(snapshot -> {
                    Users user = snapshot.exists() ? snapshot.toObject(Users.class) : null;
                    callback.onUserReceived(user);
                })
                .addOnFailureListener(e -> callback.onOperationComplete(false, "Could not load profile"));
    }

    public void checkUsernameFree(String usernameLower, String ownUid, IUserCallback callback) {
        db.collection(COLLECTION).whereEqualTo("usernameLower", usernameLower).limit(2).get()
                .addOnSuccessListener(snapshot -> {
                    for (DocumentSnapshot document : snapshot.getDocuments()) {
                        if (!document.getId().equals(ownUid)) {
                            callback.onOperationComplete(false, "Username is already taken");
                            return;
                        }
                    }
                    callback.onOperationComplete(true, "Username is free");
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "checkUsernameFree failed", e);
                    callback.onOperationComplete(false, describeError(e, "Could not check the username"));
                });
    }

    public void searchByUsername(String prefixLower, IUserCallback callback) {
        db.collection(COLLECTION)
                .whereGreaterThanOrEqualTo("usernameLower", prefixLower)
                .whereLessThanOrEqualTo("usernameLower", prefixLower + "\uf8ff")
                .limit(10).get()
                .addOnSuccessListener(snapshot -> {
                    ArrayList<Users> list = new ArrayList<>();
                    for (DocumentSnapshot document : snapshot.getDocuments()) {
                        Users user = document.toObject(Users.class);
                        if (user != null) {
                            list.add(user);
                        }
                    }
                    callback.onUsersReceived(list);
                })
                .addOnFailureListener(e -> callback.onOperationComplete(false, "Search failed"));
    }

    public void listenToUser(String uid, IUserCallback callback) {
        stopListening();
        registration = db.collection(COLLECTION).document(uid).addSnapshotListener((snapshot, error) -> {
            if (error != null || snapshot == null) {
                return;
            }
            callback.onUserReceived(snapshot.exists() ? snapshot.toObject(Users.class) : null);
        });
    }

    private String describeError(Exception e, String fallback) {
        if (e instanceof FirebaseFirestoreException) {
            switch (((FirebaseFirestoreException) e).getCode()) {
                case PERMISSION_DENIED:
                    return fallback + " (permission denied, check the Firestore rules)";
                case UNAVAILABLE:
                    return fallback + " (no connection to Firestore)";
                case NOT_FOUND:
                    return fallback + " (Firestore database was not created)";
                default:
                    return fallback + " (" + ((FirebaseFirestoreException) e).getCode() + ")";
            }
        }
        return fallback;
    }

    public void stopListening() {
        if (registration != null) {
            registration.remove();
            registration = null;
        }
    }
}
