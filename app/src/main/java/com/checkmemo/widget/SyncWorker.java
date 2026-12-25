package com.checkmemo.widget;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.BackoffPolicy;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.google.android.gms.auth.api.identity.AuthorizationRequest;
import com.google.android.gms.auth.api.identity.AuthorizationResult;
import com.google.android.gms.auth.api.identity.Identity;
import com.google.android.gms.common.api.Scope;
import com.google.android.gms.tasks.Tasks;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.Collections;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** One sync with Google Drive: read, merge into the data here, and write back when the two differ. */
public class SyncWorker extends Worker {

    private static final String ONCE = "sync", REGULAR = "sync_regular";
    private static final int TRIES = 5;

    public SyncWorker(@NonNull Context ctx, @NonNull WorkerParameters params) {
        super(ctx, params);
    }

    /** Asks only for the app's own hidden folder. */
    static AuthorizationRequest access() {
        return AuthorizationRequest.builder()
                .setRequestedScopes(Collections.singletonList(new Scope("https://www.googleapis.com/auth/drive.appdata"))).build();
    }

    private static Constraints online() {
        return new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build();
    }

    /** Syncs after a delay; a newer call replaces one that still waits. */
    static void in(Context ctx, int seconds) {
        if (!Store.syncOn(ctx)) return;
        WorkManager.getInstance(ctx).enqueueUniqueWork(ONCE, ExistingWorkPolicy.REPLACE, new OneTimeWorkRequest.Builder(SyncWorker.class)
                .setInitialDelay(seconds, TimeUnit.SECONDS).setConstraints(online())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS).build());
    }

    static void start(Context ctx) {
        Store.setSync(ctx, true);
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(REGULAR, ExistingPeriodicWorkPolicy.KEEP,
                new PeriodicWorkRequest.Builder(SyncWorker.class, 6, TimeUnit.HOURS).setConstraints(online()).build());
        in(ctx, 0);
    }

    static void stop(Context ctx) {
        Store.setSync(ctx, false);
        WorkManager.getInstance(ctx).cancelUniqueWork(ONCE);
        WorkManager.getInstance(ctx).cancelUniqueWork(REGULAR);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context ctx = getApplicationContext();
        if (!Store.syncOn(ctx)) return Result.success();
        try {
            AuthorizationResult auth = Tasks.await(Identity.getAuthorizationClient(ctx).authorize(access()), 30, TimeUnit.SECONDS);
            if (auth.hasResolution() || auth.getAccessToken() == null) return failed(ctx, "구글 계정을 다시 연결해 주세요");
            sync(ctx, new DriveClient(DriveClient.GOOGLE, auth.getAccessToken()));
            Store.synced(ctx, null);
            return Result.success();
        } catch (JSONException e) {
            return failed(ctx, "드라이브의 데이터를 읽을 수 없어요. 앱이 최신 버전인지 확인하세요");
        } catch (IOException | TimeoutException e) {
            if (getRunAttemptCount() + 1 < TRIES) return Result.retry();
            return failed(ctx, "드라이브에 연결하지 못했어요");
        } catch (ExecutionException e) {
            return failed(ctx, "구글 인증에 실패했어요");
        } catch (InterruptedException e) {
            return Result.retry();
        }
    }

    private static Result failed(Context ctx, String why) {
        Store.synced(ctx, why);
        return Result.failure();
    }

    private static void sync(Context ctx, DriveClient drive) throws IOException, JSONException {
        String text = drive.read();
        JSONObject remote = text == null ? null : Merge.read(text);
        if (remote != null) {
            Store.merge(ctx, remote);
            MemoWidget.updateAll(ctx);
        }
        JSONObject here = Merge.export(Store.load(ctx));
        if (remote == null || !Merge.same(here, remote)) drive.write(here.toString());
    }
}
