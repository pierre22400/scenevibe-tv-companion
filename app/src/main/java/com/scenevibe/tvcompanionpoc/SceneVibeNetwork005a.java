package com.scenevibe.tvcompanionpoc;

import android.net.TrafficStats;
import android.os.Process;
import android.os.SystemClock;
import android.util.Log;
import java.io.PrintWriter;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Comptage local des départs HTTPS pour la recette Sony. Les codes sont des
 * constantes de transport. Les identifiants, URL, jetons et corps restent
 * absents des diagnostics. Aucun compteur ne déclenche une requête.
 */
final class SceneVibeNetwork005a {
    private static final String TAG="SceneVibeHttp";
    private static final long started=SystemClock.elapsedRealtime();
    private static final AtomicLong attempts=new AtomicLong(), inboxAttempts=new AtomicLong();
    private static final AtomicLong replies=new AtomicLong(), inboxOk=new AtomicLong();

    /** Compte le départ au port HTTPS, indépendamment de la réception par le serveur. */
    static void attempt(String transport) {
        if(!BuildConfig.STABILIZATION_005A)return;
        attempts.incrementAndGet();
        if("inbox".equals(transport))inboxAttempts.incrementAndGet();
        Log.i(TAG,"event=HTTPS_ATTEMPT transport="+transport);
    }

    /** Compte une réponse HTTP ; seule une réponse valide du groupement confirme son contrôle positif. */
    static void reply(String transport,int status) {
        if(!BuildConfig.STABILIZATION_005A)return;
        replies.incrementAndGet();
        if("inbox".equals(transport) && status==200)inboxOk.incrementAndGet();
        Log.i(TAG,"event=HTTPS_REPLY transport="+transport+" status="+status);
    }

    /** Expose seulement les compteurs du processus et du UID Android courant au dumpsys existant. */
    static void dump(PrintWriter writer) {
        int uid=Process.myUid();
        writer.println("SV005A_NETWORK uid="+uid+" pid="+Process.myPid()+" instanceMs="+started
                +" epochMs="+System.currentTimeMillis()+" rx="+TrafficStats.getUidRxBytes(uid)
                +" tx="+TrafficStats.getUidTxBytes(uid)+" rxPackets="+TrafficStats.getUidRxPackets(uid)
                +" txPackets="+TrafficStats.getUidTxPackets(uid)+" https="+attempts.get()+" replies="+replies.get()
                +" inbox="+inboxAttempts.get()+" inboxOk="+inboxOk.get());
    }
}
