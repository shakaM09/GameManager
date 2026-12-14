package com.example.myapplication;

import android.util.Log;

import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * All Firestore access of the app: user profiles (Users), the games of a user (Users/{uid}/Games)
 * and the ratings a user received (Users/{uid}/Ratings).
 */
public class FirestoreDAO {
    private static final String TAG = "FirestoreDAODebug";
    private static final String USERS_COLLECTION = "Users";
    private static final String GAMES_COLLECTION = "Games";
    private static final String RATINGS_COLLECTION = "Ratings";

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    // ---------------------------------------------------------------- users

    public void createUser(Users user, IApiCallback<String> callback) {
        db.collection(USERS_COLLECTION).document(user.getUid()).set(user)
                .addOnSuccessListener(unused -> callback.onSuccess("Profile saved"))
                .addOnFailureListener(e -> callback.onFailure("Failed to save profile"));
    }

    /** Delivers null when the profile does not exist. */
    public void readUser(String uid, IApiCallback<Users> callback) {
        db.collection(USERS_COLLECTION).document(uid).get()
                .addOnSuccessListener(snapshot ->
                        callback.onSuccess(snapshot.exists() ? snapshot.toObject(Users.class) : null))
                .addOnFailureListener(e -> callback.onFailure("Could not load profile"));
    }

    public void checkUsernameFree(String usernameLower, String ownUid, IApiCallback<String> callback) {
        db.collection(USERS_COLLECTION).whereEqualTo("usernameLower", usernameLower).limit(2).get()
                .addOnSuccessListener(snapshot -> {
                    for (DocumentSnapshot document : snapshot.getDocuments()) {
                        if (!document.getId().equals(ownUid)) {
                            callback.onFailure("Username is already taken");
                            return;
                        }
                    }
                    callback.onSuccess("Username is free");
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "checkUsernameFree failed", e);
                    callback.onFailure(describeError(e, "Could not check the username"));
                });
    }

    public void searchByUsername(String prefixLower, IApiCallback<ArrayList<Users>> callback) {
        db.collection(USERS_COLLECTION)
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
                    callback.onSuccess(list);
                })
                .addOnFailureListener(e -> callback.onFailure("Search failed"));
    }

    /** The caller must call remove() on the returned registration when it stops listening. */
    public ListenerRegistration listenToUser(String uid, IApiCallback<Users> callback) {
        return db.collection(USERS_COLLECTION).document(uid).addSnapshotListener((snapshot, error) -> {
            if (error != null || snapshot == null) {
                return;
            }
            callback.onSuccess(snapshot.exists() ? snapshot.toObject(Users.class) : null);
        });
    }

    // ---------------------------------------------------------------- games

    public void createGame(String ownerUid, Games game, IApiCallback<String> callback) {
        DocumentReference document = gamesOf(ownerUid).document(game.getName());
        document.get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot.exists()) {
                        callback.onFailure("A game with this name already exists");
                        return;
                    }
                    document.set(game)
                            .addOnSuccessListener(unused -> callback.onSuccess("Game added"))
                            .addOnFailureListener(e -> callback.onFailure("Failed to add game"));
                })
                .addOnFailureListener(e -> callback.onFailure("Failed to add game"));
    }

    public void readAllGames(String ownerUid, IApiCallback<ArrayList<Games>> callback) {
        readGames(gamesOf(ownerUid), callback);
    }

    public void readHoursMoreThan(String ownerUid, double hours, IApiCallback<ArrayList<Games>> callback) {
        readGames(gamesOf(ownerUid).whereGreaterThan("hours", hours), callback);
    }

    public void readHoursLessThan(String ownerUid, double hours, IApiCallback<ArrayList<Games>> callback) {
        readGames(gamesOf(ownerUid).whereLessThan("hours", hours), callback);
    }

    public void readByPriority(String ownerUid, int priority, IApiCallback<ArrayList<Games>> callback) {
        readGames(gamesOf(ownerUid).whereEqualTo("priority", priority), callback);
    }

    public void updateGame(String ownerUid, String name, Integer priority, Double hours, String imageBase64,
                           IApiCallback<String> callback) {
        Map<String, Object> updates = new HashMap<>();
        if (priority != null) {
            updates.put("priority", priority);
        }
        if (hours != null) {
            updates.put("hours", hours);
        }
        if (imageBase64 != null) {
            updates.put("imageBase64", imageBase64);
        }
        gamesOf(ownerUid).document(name).update(updates)
                .addOnSuccessListener(unused -> callback.onSuccess("Game updated"))
                .addOnFailureListener(e -> callback.onFailure("Game not found or update failed"));
    }

    public void deleteGame(String ownerUid, String name, IApiCallback<String> callback) {
        DocumentReference document = gamesOf(ownerUid).document(name);
        document.get()
                .addOnSuccessListener(snapshot -> {
                    if (!snapshot.exists()) {
                        callback.onFailure("Game not found");
                        return;
                    }
                    document.delete()
                            .addOnSuccessListener(unused -> callback.onSuccess("Game deleted"))
                            .addOnFailureListener(e -> callback.onFailure("Failed to delete game"));
                })
                .addOnFailureListener(e -> callback.onFailure("Failed to delete game"));
    }

    /** The caller must call remove() on the returned registration when it stops listening. */
    public ListenerRegistration listenToGames(String ownerUid, IApiCallback<ArrayList<Games>> callback) {
        return gamesOf(ownerUid).addSnapshotListener((snapshot, error) -> {
            if (error != null || snapshot == null) {
                return;
            }
            callback.onSuccess(toList(snapshot));
        });
    }

    // -------------------------------------------------------------- ratings

    public void setRating(String ownerUid, String raterUid, int rating, IApiCallback<String> callback) {
        Map<String, Object> record = new HashMap<>();
        record.put("raterUid", raterUid);
        record.put("rating", rating);
        db.collection(USERS_COLLECTION).document(ownerUid)
                .collection(RATINGS_COLLECTION).document(raterUid).set(record)
                .addOnSuccessListener(unused -> callback.onSuccess("Rating saved"))
                .addOnFailureListener(e -> callback.onFailure("Failed to save rating"));
    }

    public void readRatings(String ownerUid, String viewerUid, IApiCallback<RatingSummary> callback) {
        db.collection(USERS_COLLECTION).document(ownerUid)
                .collection(RATINGS_COLLECTION).get()
                .addOnSuccessListener(snapshot -> {
                    double sum = 0;
                    int count = 0;
                    int myRating = 0;
                    for (DocumentSnapshot document : snapshot.getDocuments()) {
                        Long value = document.getLong("rating");
                        if (value == null) {
                            continue;
                        }
                        sum += value;
                        count++;
                        if (document.getId().equals(viewerUid)) {
                            myRating = value.intValue();
                        }
                    }
                    double average = count == 0 ? 0 : sum / count;
                    callback.onSuccess(new RatingSummary(average, count, myRating));
                })
                .addOnFailureListener(e -> callback.onFailure("Could not load ratings"));
    }

    // -------------------------------------------------------------- helpers

    private CollectionReference gamesOf(String ownerUid) {
        return db.collection(USERS_COLLECTION).document(ownerUid).collection(GAMES_COLLECTION);
    }

    // A failed read is reported as an empty list, like before
    private void readGames(Query query, IApiCallback<ArrayList<Games>> callback) {
        query.get()
                .addOnSuccessListener(snapshot -> callback.onSuccess(toList(snapshot)))
                .addOnFailureListener(e -> callback.onSuccess(new ArrayList<>()));
    }

    private ArrayList<Games> toList(QuerySnapshot snapshot) {
        ArrayList<Games> list = new ArrayList<>();
        for (DocumentSnapshot document : snapshot.getDocuments()) {
            Games game = document.toObject(Games.class);
            if (game != null) {
                list.add(game);
            }
        }
        return list;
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
}
