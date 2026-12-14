package com.example.myapplication;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

public class GameDetailsViewModel extends ViewModel {

    private final ApiClient apiClient = new ApiClient();
    private final MutableLiveData<GameInfo> info = new MutableLiveData<>();
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<String> error = new MutableLiveData<>();
    private boolean started = false;

    public LiveData<GameInfo> getInfo() {
        return info;
    }

    public LiveData<Boolean> getLoading() {
        return loading;
    }

    public LiveData<String> getError() {
        return error;
    }

    public void load(String gameName) {
        if (started) {
            return;
        }
        started = true;
        loading.setValue(true);
        apiClient.searchGame(gameName, new IApiCallback<Integer>() {
            @Override
            public void onSuccess(Integer id) {
                if (id < 0) {
                    fail("No information found for this game");
                    return;
                }
                loadDetails(id);
            }

            @Override
            public void onFailure(String message) {
                fail(message);
            }
        });
    }

    private void loadDetails(int id) {
        apiClient.getGame(id, new IApiCallback<GameInfo>() {
            @Override
            public void onSuccess(GameInfo gameInfo) {
                info.postValue(gameInfo);
                loadTrailer(id, gameInfo);
            }

            @Override
            public void onFailure(String message) {
                fail(message);
            }
        });
    }

    private void loadTrailer(int id, GameInfo gameInfo) {
        apiClient.getTrailerUrl(id, new IApiCallback<String>() {
            @Override
            public void onSuccess(String trailerUrl) {
                gameInfo.setTrailerUrl(trailerUrl);
                info.postValue(gameInfo);
                loading.postValue(false);
            }

            @Override
            public void onFailure(String message) {
                loading.postValue(false);
            }
        });
    }

    private void fail(String message) {
        loading.postValue(false);
        error.postValue(message);
    }
}
