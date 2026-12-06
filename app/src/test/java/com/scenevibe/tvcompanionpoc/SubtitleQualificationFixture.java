package com.scenevibe.tvcompanionpoc;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Six deterministic synthetic TEXT scenes plus one existing, hashed test tone.
 * The legacy manifest contains no new layout fields. The track snapshot alone
 * supplies the styles, exercising the real package framing and v48 fallback.
 */
final class SubtitleQualificationFixture {
    /** Build the mixed fixture from an already authorized synthetic test envelope. */
    static byte[] build(byte[] original, boolean styled) throws Exception {
        return build(original,styled,true);
    }

    /** Keep the same six TEXT windows and remove AUDIO events and declarations together. */
    static byte[] build(byte[] original, boolean styled, boolean audio) throws Exception {
        return build(original,styled,audio,6,5000L,8000L,5000L);
    }

    /** Mirror zero-start consecutive TEXT windows without including any owner's editorial content. */
    static byte[] publicConsecutiveText(byte[] original,int count,long duration) throws Exception {
        return build(original,true,false,count,0L,duration,duration);
    }

    /** Seal the exact source, calendar and optional resource structure of a synthetic snapshot. */
    private static byte[] build(byte[] original, boolean styled, boolean audio,int count,long begin,long spacing,long duration) throws Exception {
        JSONObject profile = new JSONObject(new String(original, StandardCharsets.UTF_8));
        JSONObject track = decode(profile, "trackBase64");
        JSONObject runtime = decode(profile, "runtimeBase64");
        JSONObject manifest = decode(profile, "manifestBase64");
        JSONArray resourceRows = new JSONArray(new String(Base64.getDecoder().decode(profile.getString("resourceManifestBase64")), StandardCharsets.UTF_8));
        JSONObject resource = track.getJSONArray("resources").getJSONObject(0);
        JSONObject audioRow = null;
        for (int i=0; i<resourceRows.length(); i++) {
            JSONObject row=resourceRows.getJSONObject(i);
            if (resource.getString("id").equals(row.getString("resourceId"))) audioRow=row;
        }
        if(audioRow==null) throw new IllegalArgumentException("TEST_RESOURCE_MISSING");

        JSONArray events=new JSONArray(), comments=new JSONArray(), scenes=new JSONArray();
        JSONObject first=manifest.getJSONArray("scenes").getJSONObject(0);
        for (int i=0; i<count; i++) {
            String id="text:"+(i+1);
            String text=i==4?"Cette ligne passe à droite, même quand le texte doit revenir à la ligne. ".repeat(9).trim()
                    : new String[]{"Une lumière au fond du cadre", "La caméra observe sans intervenir", "Retour au style général",
                        "Un aparté sans fond", "", "Même position, avant la fin"}[i];
            long at=begin+i*spacing;
            JSONObject identity=new JSONObject().put("id",id).put("startMs",at).put("durationMs",duration);
            comments.put(new JSONObject(identity.toString()).put("text",text));
            JSONObject scene=new JSONObject(first.toString()).put("id",id).put("startMs",at).put("durationMs",duration);
            scene.getJSONArray("elements").getJSONObject(0).put("id",id+":text").put("text",text);
            scenes.put(scene);
            JSONObject presentation=new JSONObject().put("style","COMMENT_CARD");
            if(styled) presentation.put("subtitle",style(i));
            events.put(identity.put("type","TEXT").put("content",new JSONObject().put("text",text)).put("presentation",presentation));
        }
        if(audio) events.put(new JSONObject().put("id","audio:1").put("type","AUDIO").put("startMs",53000L)
                .put("durationMs",audioRow.getLong("durationMs")).put("resourceId",resource.getString("id"))
                .put("presentation",new JSONObject().put("gain",1)));
        track.put("events",events).put("resources",audio?new JSONArray().put(resource):new JSONArray());
        if(!audio) track.getJSONObject("requirements").put("eventTypes",new JSONArray().put("TEXT"))
                .put("audioMimes",new JSONArray());
        runtime.put("comments",comments);
        manifest.put("scenes",scenes);
        JSONObject identity=profile.getJSONObject("identity");
        identity.put("snapshotSha256",encode(profile,"trackBase64",track.toString()));
        String resourceDigest=encode(profile,"resourceManifestBase64",(audio?new JSONArray().put(audioRow):new JSONArray()).toString());
        if(identity.has("resourceManifestSha256"))identity.put("resourceManifestSha256",resourceDigest);
        profile.put("runtimeSha256",encode(profile,"runtimeBase64",runtime.toString()));
        profile.put("manifestSha256",encode(profile,"manifestBase64",manifest.toString()));
        return profile.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** Remove the transport resource list while deliberately keeping the editorial AUDIO event. */
    static byte[] withoutRequiredResources(byte[] original) throws Exception {
        JSONObject profile=new JSONObject(new String(original,StandardCharsets.UTF_8));
        String digest=encode(profile,"resourceManifestBase64","[]");
        JSONObject identity=profile.getJSONObject("identity");
        if(identity.has("resourceManifestSha256"))identity.put("resourceManifestSha256",digest);
        return profile.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** Decode one trusted fixture member without assuming a specific JSON property order. */
    private static JSONObject decode(JSONObject profile,String key) throws Exception {
        return new JSONObject(new String(Base64.getDecoder().decode(profile.getString(key)), StandardCharsets.UTF_8));
    }

    /** Bind new fixture bytes exactly under the same SHA-256 convention as Cloud. */
    private static String encode(JSONObject profile,String key,String text) throws Exception {
        byte[] bytes=text.getBytes(StandardCharsets.UTF_8);
        profile.put(key,Base64.getEncoder().encodeToString(bytes));
        return MultimediaDeliveryProfile.hash(bytes);
    }

    /** Resolve the controlled styles matching the owner's six-cue test scenario. */
    static JSONObject style(int index) throws Exception {
        double x=index==1?0:index==4?1:0.5;
        double y=index==1?0:index==3?0.35:index==4?0.5:1;
        return new JSONObject().put("size",index==4?76:46).put("color",index==3?"#ffffff":"#112233")
                .put("italic",index==1||index==3).put("background",index==3?"transparent":index==4?"#ece8da":"#ffffff")
                .put("position",new JSONObject().put("x",x).put("y",y));
    }
}
