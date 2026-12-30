package emu.grasscutter.server.http.handlers;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.net.proto.MiliastraWeb.*;
import emu.grasscutter.net.proto.MiliastraWebAnswerOuterClass.MiliastraWebAnswer;
import org.junit.jupiter.api.Test;

final class MiliastraWebHandlerTest {
    private static final String ADDRESS = "http://server/miliastra";

    @Test
    void theSearchHasItsOwnOrderOfFields() throws Exception {
        var search =
                _WonderlandSearchAnswer.parseFrom(
                        MiliastraWebHandler.answer(
                                "/miliastra/42/v1/level_rec/search",
                                _WonderlandSearchReq.newBuilder()
                                        .setKeyword("no such Wonderland")
                                        .setSearchName("All_Level_Search")
                                        .build()
                                        .toByteArray(),
                                ADDRESS));
        assertEquals("OK", search.getMessage());
        // Without the name the game does not know which of its lists the answer is for.
        assertEquals("All_Level_Search", search.getSearchName());
        assertEquals(1, search.getData().getPage());
        assertEquals(0, search.getData().getCardListCount());
    }

    @Test
    void theIndexAlwaysHasItsLists() throws Exception {
        var index =
                MiliastraWebAnswer.parseFrom(
                        MiliastraWebHandler.answer(
                                "/miliastra/42/v1/level_rec/index", new byte[0], ADDRESS));
        assertEquals(0, index.getRetcode());
        assertTrue(_WonderlandIndex.parseFrom(index.getData()).hasPopular());
    }

    @Test
    void anUnknownWonderlandHasNoPage() throws Exception {
        var question = _WonderlandDetailReq.newBuilder().setGuid(5).build().toByteArray();
        var detail =
                MiliastraWebAnswer.parseFrom(
                        MiliastraWebHandler.answer(
                                "/miliastra/42/v1/levels/detail", question, ADDRESS));
        assertTrue(detail.getData().isEmpty());
    }
}
