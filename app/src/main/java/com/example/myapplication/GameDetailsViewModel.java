package com.example.myapplication;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

public class GameDetailsViewModel extends ViewModel {

    private final RawgClient rawgClient = new RawgClient();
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
        rawgClient.searchGame(gameName, new IApiCallback<RawgSearchResponse>() {
            @Override
            public void onSuccess(RawgSearchResponse result) {
                int id = result.getFirstId();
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
        rawgClient.getGame(id, new IApiCallback<RawgGameResponse>() {
            @Override
            public void onSuccess(RawgGameResponse result) {
                GameInfo gameInfo = new GameInfo(result.getName(), result.getDescription(),
                        result.getPlatformsText(), result.getImageUrl());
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
        rawgClient.getTrailers(id, new IApiCallback<RawgMoviesResponse>() {
            @Override
            public void onSuccess(RawgMoviesResponse result) {
                gameInfo.setTrailerUrl(result.getFirstTrailerUrl());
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
