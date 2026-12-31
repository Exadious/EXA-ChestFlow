package de.exadious.chestflow;

import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CommandWordsTest {
    @Test void parsesQuotedAndPlainNames(){
        assertArrayEquals(new String[]{"rename","Building Mats 1","New Group"},CommandWords.quoted(new String[]{"rename","\"Building","Mats","1\"","\"New","Group\""}));
        String[] open=CommandWords.quoted(new String[]{"open","Building","Mats","1"});
        assertEquals("Building Mats 1",CommandWords.join(open,1,open.length));
        assertThrows(IllegalArgumentException.class,()->CommandWords.quoted(new String[]{"rename","\"unclosed"}));
    }
    @Test void renamesOnlyWhenPrefixUnambiguous(){
        String[] words={"rename","Building","Mats","1","New","Group"};
        assertEquals(new CommandWords.Rename("Building Mats 1","New Group"),CommandWords.rename(words,Set.of("Building Mats 1")::contains));
        assertThrows(IllegalArgumentException.class,()->CommandWords.rename(words,Set.of("Building","Building Mats 1")::contains));
        assertThrows(IllegalArgumentException.class,()->CommandWords.rename(words,Set.of("Other")::contains));
    }
    @Test void quotedOrArrowDisambiguates(){
        assertEquals(new CommandWords.Rename("Building Mats 1","New Group"),CommandWords.rename(new String[]{"rename","Building Mats 1","New Group"},name->true));
        assertEquals(new CommandWords.Rename("Building Mats 1","New Group"),CommandWords.rename(new String[]{"rename","Building","Mats","1","->","New","Group"},name->true));
        assertThrows(IllegalArgumentException.class,()->CommandWords.rename(new String[]{"rename","->","New"},name->true));
        assertThrows(IllegalArgumentException.class,()->CommandWords.rename(new String[]{"rename","A","->","B","->","C"},name->true));
    }
}
