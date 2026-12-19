package com.zerovisual.music;

import java.net.*;
import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;

public class MusicBridgeTest {
    static String send(String[] pair, String body) throws Exception {
        HttpURLConnection c=(HttpURLConnection)new URL("http://127.0.0.1:"+pair[1]+"/music").openConnection();
        c.setRequestProperty("X-ZV-Key",pair[2]);
        c.setDoOutput(true);
        c.setReadTimeout(5000);
        try(OutputStream out=c.getOutputStream()){out.write(body.getBytes(StandardCharsets.UTF_8));}
        if(c.getResponseCode()!=200) return ""+c.getResponseCode();
        try(Scanner s=new Scanner(c.getInputStream(),"UTF-8")){return s.useDelimiter("\\A").next();}
    }
    public static void main(String[] args) throws Exception {
        String[] pair=BrowserMusic.pair().split("-",3);
        try {
            if(!"403".equals(send(new String[]{"",pair[1],"bad"},"{}"))) throw new AssertionError();
            String reply = send(pair,"{\"list\":\"#ZV\\tSpotify\\nArtist\\tSong\"}");
            if(!reply.startsWith("key:") || !"403".equals(send(pair,"{}"))) throw new AssertionError();
            pair[2]=reply.substring(4);
            if(!BrowserMusic.tracks.get(0).title.equals("Song")) throw new AssertionError();
            BrowserMusic.command("next");
            if(!"next".equals(send(pair,"{}")) || !"ok".equals(send(pair,"{}"))) throw new AssertionError();
            System.out.println("Bridge OK");
        } finally {BrowserMusic.stop();}
        if(args.length==0) return;
        for(String source:new String[]{"SomaFM","HearThis","Funkwhale"}) {
            try {
                List<MusicTrack> result=ExtraCatalog.search(source,source.equals("SomaFM")?"":"house");
                System.out.println(source+" "+result.size());
                HttpURLConnection c=(HttpURLConnection)new URL(result.get(0).stream).openConnection();
                c.setReadTimeout(20000);
                c.setRequestProperty("User-Agent","ZeroVisual");
                c.setConnectTimeout(10000);
                try(InputStream in=c.getInputStream()){System.out.println(c.getContentType()+" bytes="+in.read(new byte[1024]));}
                finally {c.disconnect();}
            } catch(Exception e){throw new AssertionError(source,e);}
        }
    }
}
