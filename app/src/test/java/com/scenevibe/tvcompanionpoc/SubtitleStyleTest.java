package com.scenevibe.tvcompanionpoc;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

/**
 * Tests du contrat style du Companion. Le port durée reste synthétique dans
 * la JVM, tandis que le test Android dédié utilise le vrai décodeur.
 */
public final class SubtitleStyleTest {
    /** Le paquet historique garde son manifeste tandis que la scène 2 seule change de position. */
    @Test public void acceptsTheSameEnvelopeWithOrWithoutOptionalStyles() throws Exception {
        var source=Files.readAllBytes(Path.of("src/androidTest/assets/realtrack001/profile.json"));
        var modern=new MultimediaDeliveryProfile(SubtitleQualificationFixture.build(source,true));
        var legacy=new MultimediaDeliveryProfile(SubtitleQualificationFixture.build(source,false));
        assertArrayEquals(legacy.manifestBytes,modern.manifestBytes);
        var resources=new HashMap<String,byte[]>();
        for(var row:modern.resources)resources.put(row.sha256,
                Files.readAllBytes(Path.of("src/androidTest/assets/realtrack001",row.sha256+".mp3")));
        var original=legacy.prepare(resources,bytes->3000);
        var track=modern.prepare(resources,bytes->3000);
        assertEquals(7,track.calendar.events().size());
        assertEquals(1,track.audio.size());
        for(var scene:original.originalManifest.scenes)assertNull(scene.elements.get(0).subtitle);
        var scenes=track.originalManifest.scenes;
        assertEquals(0.5,scenes.get(0).elements.get(0).subtitle.x,0);
        assertEquals(0,scenes.get(1).elements.get(0).subtitle.x,0);
        assertTrue(scenes.get(1).elements.get(0).subtitle.italic);
        assertEquals(0.5,scenes.get(2).elements.get(0).subtitle.x,0);
        assertEquals("transparent",scenes.get(3).elements.get(0).backgroundColor);
        assertEquals("#ece8da",scenes.get(4).elements.get(0).backgroundColor);
        assertEquals(76,scenes.get(4).elements.get(0).fontSize);
    }

    /** Même position relative sur TV HD et UHD, à l'arrondi du pixel près. */
    @Test public void safeTravelAccountsForTheMeasuredCard() {
        for(int width:new int[]{1280,1920,3840}) {
            int extent=width/2;
            assertEquals(Math.round(width*0.05),SubtitleStyle.origin(width,extent,0));
            assertEquals(width-Math.round(width*0.05),SubtitleStyle.origin(width,extent,1)+extent);
            assertEquals(width/2,SubtitleStyle.origin(width,extent,0.5)+extent/2);
        }
    }

    /** Aucun nombre JSON invalide ou champ narratif ne devient un paramètre du renderer. */
    @Test public void refusesInvalidValues() throws Exception {
        assertNull(SubtitleStyle.read(new JSONObject()));
        for(Object value:new Object[]{-0.1,1.1,"0.2",JSONObject.NULL}) {
            var params=SubtitleQualificationFixture.style(1);
            params.getJSONObject("position").put("x",value);
            assertThrows(IllegalArgumentException.class,()->SubtitleStyle.read(new JSONObject().put("subtitle",params)));
        }
        for(var entry:java.util.Map.of("size",77,"color","red","italic","false","background","#ffc","unexpected",true).entrySet()) {
            var params=SubtitleQualificationFixture.style(1).put(entry.getKey(),entry.getValue());
            assertThrows(IllegalArgumentException.class,()->SubtitleStyle.read(new JSONObject().put("subtitle",params)));
        }
    }
}
