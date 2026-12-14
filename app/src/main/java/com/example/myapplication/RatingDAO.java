package com.example.myapplication;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class RatingDAO {
    private static final String USERS_COLLECTION = "Users";
    private static final String RATINGS_COLLECTION = "Ratings";
    private final FirebaseFirestore db;

    public RatingDAO() {
        db = FirebaseFirestore.getInstance();
    }

    public void setRating(String ownerUid, String raterUid, int rating, IRatingCallback callback) {
        Map<String, Object> record = new HashMap<>();
        record.put("raterUid", raterUid);
        record.put("rating", rating);
        db.collection(USERS_COLLECTION).document(ownerUid)
                .collection(RATINGS_COLLECTION).document(raterUid).set(record)
                .addOnSuccessListener(unused -> callback.onOperationComplete(true, "Rating saved"))
                .addOnFailureListener(e -> callback.onOperationComplete(false, "Failed to save rating"));
    }

    public void readRatings(String ownerUid, String viewerUid, IRatingCallback callback) {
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
                    callback.onRatingsReceived(new RatingSummary(average, count, myRating));
                })
                .addOnFailureListener(e -> callback.onOperationComplete(false, "Could not load ratings"));
    }
}
