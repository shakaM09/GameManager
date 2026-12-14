package com.example.myapplication;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Locale;

public class GamesListViewModel extends ViewModel {

    public static final int FILTER_ALL = 0;
    public static final int FILTER_MORE = 1;
    public static final int FILTER_LESS = 2;
    public static final int FILTER_P1 = 3;
    public static final int FILTER_P2 = 4;
    public static final int FILTER_P3 = 5;

    private final UserDAO userDAO = new UserDAO();
    private final UserDAO viewerDAO = new UserDAO();
    private final RatingDAO ratingDAO = new RatingDAO();
    private final GeminiClient geminiClient = new GeminiClient();
    private final MutableLiveData<Users> owner = new MutableLiveData<>();
    private final MutableLiveData<Users> viewer = new MutableLiveData<>();
    private final MutableLiveData<ArrayList<Games>> games = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<Double> totalHours = new MutableLiveData<>(0.0);
    private final MutableLiveData<RatingSummary> rating = new MutableLiveData<>();
    private final MutableLiveData<Boolean> aiLoading = new MutableLiveData<>(false);
    private final MutableLiveData<Event<String>> aiAnswer = new MutableLiveData<>();
    private final MutableLiveData<Event<String>> message = new MutableLiveData<>();
    private final MutableLiveData<Boolean> searching = new MutableLiveData<>(false);
    private final MutableLiveData<Event<ArrayList<Users>>> searchResults = new MutableLiveData<>();
    private final MutableLiveData<Event<Boolean>> editorDone = new MutableLiveData<>();

    private FirestoreDAO gamesDAO;
    private String ownerUid;
    private String viewerUid;
    private boolean ownList;
    private boolean initialized = false;
    private int currentFilter = FILTER_ALL;
    private ArrayList<Games> allGames = new ArrayList<>();

    public boolean init(String requestedOwnerUid) {
        if (initialized) {
            return true;
        }
        FirebaseUser firebaseUser = FirebaseAuth.getInstance().getCurrentUser();
        if (firebaseUser == null) {
            return false;
        }
        initialized = true;
        viewerUid = firebaseUser.getUid();
        ownerUid = requestedOwnerUid == null ? viewerUid : requestedOwnerUid;
        ownList = ownerUid.equals(viewerUid);
        gamesDAO = new FirestoreDAO(ownerUid);
        if (!ownList) {
            userDAO.readUser(ownerUid, new IUserCallback() {
                @Override
                public void onUserReceived(Users user) {
                    owner.setValue(user);
                }
            });
        }
        loadRatings();
        return true;
    }

    public LiveData<Users> getOwner() {
        return owner;
    }

    public LiveData<Users> getViewer() {
        return viewer;
    }

    public LiveData<Boolean> getSearching() {
        return searching;
    }

    public LiveData<Event<ArrayList<Users>>> getSearchResults() {
        return searchResults;
    }

    public LiveData<Event<Boolean>> getEditorDone() {
        return editorDone;
    }

    public LiveData<ArrayList<Games>> getGames() {
        return games;
    }

    public LiveData<Double> getTotalHours() {
        return totalHours;
    }

    public LiveData<RatingSummary> getRating() {
        return rating;
    }

    public LiveData<Boolean> getAiLoading() {
        return aiLoading;
    }

    public LiveData<Event<String>> getAiAnswer() {
        return aiAnswer;
    }

    public LiveData<Event<String>> getMessage() {
        return message;
    }

    public boolean isOwnList() {
        return ownList;
    }

    public void startListening() {
        if (gamesDAO == null) {
            return;
        }
        viewerDAO.listenToUser(viewerUid, new IUserCallback() {
            @Override
            public void onUserReceived(Users user) {
                viewer.setValue(user);
                if (ownList) {
                    owner.setValue(user);
                }
            }
        });
        gamesDAO.listenToAllDocumentsChange(new IFirestoreCallback() {
            @Override
            public void onDataReceived(ArrayList<Games> loaded) {
                allGames = loaded;
                double sum = 0;
                for (Games game : loaded) {
                    sum += game.getHours();
                }
                totalHours.setValue(sum);
                loadCurrentFilter();
            }
        });
    }

    public void stopListening() {
        viewerDAO.stopListening();
        if (gamesDAO != null) {
            gamesDAO.stopListening();
        }
    }

    public void setFilter(int filter) {
        currentFilter = filter;
        loadCurrentFilter();
    }

    private void loadCurrentFilter() {
        IFirestoreCallback callback = new IFirestoreCallback() {
            @Override
            public void onDataReceived(ArrayList<Games> loaded) {
                Collections.sort(loaded, (a, b) -> {
                    if (a.getPriority() != b.getPriority()) {
                        return Integer.compare(a.getPriority(), b.getPriority());
                    }
                    return a.getName().compareToIgnoreCase(b.getName());
                });
                games.setValue(loaded);
            }
        };
        switch (currentFilter) {
            case FILTER_MORE:
                gamesDAO.readHoursMoreThan(10, callback);
                break;
            case FILTER_LESS:
                gamesDAO.readHoursLessThan(10, callback);
                break;
            case FILTER_P1:
                gamesDAO.readByPriority(1, callback);
                break;
            case FILTER_P2:
                gamesDAO.readByPriority(2, callback);
                break;
            case FILTER_P3:
                gamesDAO.readByPriority(3, callback);
                break;
            default:
                gamesDAO.readAllDocuments(callback);
                break;
        }
    }

    public void loadRatings() {
        ratingDAO.readRatings(ownerUid, viewerUid, new IRatingCallback() {
            @Override
            public void onRatingsReceived(RatingSummary summary) {
                rating.setValue(summary);
            }

            @Override
            public void onOperationComplete(boolean success, String messageText) {
                message.setValue(new Event<>(messageText));
            }
        });
    }

    public void rate(int stars) {
        if (ownList || stars < 1 || stars > 5) {
            return;
        }
        ratingDAO.setRating(ownerUid, viewerUid, stars, new IRatingCallback() {
            @Override
            public void onOperationComplete(boolean success, String messageText) {
                message.setValue(new Event<>(messageText));
                if (success) {
                    loadRatings();
                }
            }
        });
    }

    public void askAiWhatToPlay() {
        if (allGames.isEmpty()) {
            message.setValue(new Event<>("Add some games first"));
            return;
        }
        StringBuilder prompt = new StringBuilder();
        prompt.append("I keep a backlog of video games I want to play. ");
        prompt.append("For each game I give its priority (1 = most important, 3 = least important) ");
        prompt.append("and the hours it takes me to finish it. ");
        prompt.append("Tell me which single game I should play next and explain why in two short sentences. ");
        prompt.append("Then suggest one similar game that is not on my list. ");
        prompt.append("Keep the whole answer under 80 words.\n\nMy games:\n");
        for (Games game : allGames) {
            prompt.append("- ").append(game.getName())
                    .append(" | priority: ").append(game.getPriority())
                    .append(" | hours: ").append(String.format(Locale.US, "%.1f", game.getHours()))
                    .append("\n");
        }
        aiLoading.setValue(true);
        geminiClient.ask(prompt.toString(), new IApiCallback<String>() {
            @Override
            public void onSuccess(String result) {
                aiLoading.postValue(false);
                aiAnswer.postValue(new Event<>(result));
            }

            @Override
            public void onFailure(String errorMessage) {
                aiLoading.postValue(false);
                message.postValue(new Event<>(errorMessage));
            }
        });
    }

    public void signOut() {
        FirebaseAuth.getInstance().signOut();
    }

    public void searchUsers(String query) {
        String prefix = query.trim().toLowerCase(Locale.ROOT);
        if (prefix.isEmpty()) {
            message.setValue(new Event<>("Enter a username to search"));
            return;
        }
        searching.setValue(true);
        userDAO.searchByUsername(prefix, new IUserCallback() {
            @Override
            public void onUsersReceived(ArrayList<Users> users) {
                searching.setValue(false);
                ArrayList<Users> others = new ArrayList<>();
                for (Users user : users) {
                    if (!user.getUid().equals(viewerUid)) {
                        others.add(user);
                    }
                }
                if (others.isEmpty()) {
                    message.setValue(new Event<>("No user found"));
                } else {
                    searchResults.setValue(new Event<>(others));
                }
            }

            @Override
            public void onOperationComplete(boolean success, String messageText) {
                searching.setValue(false);
                message.setValue(new Event<>(messageText));
            }
        });
    }

    public void addGame(String name, String priorityText, String hoursText, String imageBase64) {
        if (!ownList) {
            return;
        }
        if (name.isEmpty() || priorityText.isEmpty() || hoursText.isEmpty()) {
            message.setValue(new Event<>("Please fill all fields"));
            return;
        }
        if (name.contains("/")) {
            message.setValue(new Event<>("Name cannot contain /"));
            return;
        }
        Integer priority = parsePriority(priorityText);
        Double hours = parseHours(hoursText);
        if (priority == null || hours == null) {
            return;
        }
        gamesDAO.createDocument(new Games(name, priority, hours, imageBase64 == null ? "" : imageBase64), editorCallback());
    }

    public void updateGame(String name, String priorityText, String hoursText, String imageBase64) {
        if (!ownList) {
            return;
        }
        if (name.isEmpty()) {
            message.setValue(new Event<>("Enter the game name"));
            return;
        }
        Integer priority = null;
        Double hours = null;
        if (!priorityText.isEmpty()) {
            priority = parsePriority(priorityText);
            if (priority == null) {
                return;
            }
        }
        if (!hoursText.isEmpty()) {
            hours = parseHours(hoursText);
            if (hours == null) {
                return;
            }
        }
        if (priority == null && hours == null && imageBase64 == null) {
            message.setValue(new Event<>("Nothing to update"));
            return;
        }
        gamesDAO.updateDocument(name, priority, hours, imageBase64, editorCallback());
    }

    public void deleteGame(String name) {
        if (!ownList) {
            return;
        }
        if (name.isEmpty()) {
            message.setValue(new Event<>("Enter the game name"));
            return;
        }
        gamesDAO.deleteDocument(name, editorCallback());
    }

    private Integer parsePriority(String text) {
        try {
            int priority = Integer.parseInt(text);
            if (priority < 1 || priority > 3) {
                message.setValue(new Event<>("Priority must be 1, 2 or 3"));
                return null;
            }
            return priority;
        } catch (NumberFormatException e) {
            message.setValue(new Event<>("Priority must be 1, 2 or 3"));
            return null;
        }
    }

    private Double parseHours(String text) {
        try {
            double hours = Double.parseDouble(text);
            if (hours < 0) {
                message.setValue(new Event<>("Hours cannot be negative"));
                return null;
            }
            return hours;
        } catch (NumberFormatException e) {
            message.setValue(new Event<>("Hours must be a number"));
            return null;
        }
    }

    private IFirestoreCallback editorCallback() {
        return new IFirestoreCallback() {
            @Override
            public void onOperationComplete(boolean success, String messageText) {
                message.setValue(new Event<>(messageText));
                if (success) {
                    editorDone.setValue(new Event<>(true));
                }
            }
        };
    }

    @Override
    protected void onCleared() {
        stopListening();
    }
}
