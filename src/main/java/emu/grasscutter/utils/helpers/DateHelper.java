package emu.grasscutter.utils.helpers;

import java.util.*;

public interface DateHelper {
    static int getUnixTime(Date localDateTime) {
        return (int) (localDateTime.getTime() / 1000L);
    }
}
