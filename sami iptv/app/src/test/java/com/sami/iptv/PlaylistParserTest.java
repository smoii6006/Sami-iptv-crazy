package com.sami.iptv;

import org.junit.Test;
import static org.junit.Assert.*;

public class PlaylistParserTest {
    @Test public void parsesLiveChannelAndMovieByGroup() {
        String playlist =
            "#EXTM3U\n" +
            "#EXTINF:-1 tvg-id=\"news\" tvg-logo=\"https://example.com/news.png\" group-title=\"News\",News Channel\n" +
            "https://example.com/live.m3u8\n" +
            "#EXTINF:-1 group-title=\"Movies\",Sample Film\n" +
            "https://example.com/movie.mp4\n";
        Catalog c=PlaylistParser.parse(playlist);
        assertEquals(1,c.live.size());
        assertEquals(1,c.movies.size());
        assertEquals("News Channel",c.live.get(0).name);
        assertEquals("Movies",c.movies.get(0).category);
    }

    @Test public void emptyPlaylistProducesEmptyCatalog() {
        Catalog c=PlaylistParser.parse("#EXTM3U\n#EXTVLCOPT:http-user-agent=test\n");
        assertTrue(c.live.isEmpty());
        assertTrue(c.movies.isEmpty());
    }
}
