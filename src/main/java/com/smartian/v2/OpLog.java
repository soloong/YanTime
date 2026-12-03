package com.smartian.v2;

import com.smartian.v2.utils.ParserTime;

import java.util.logging.Logger;


/**
 * Created by tianweitong on 2020/2/27.
 */

public class OpLog {

    public static boolean canUse = false;

    public static void e(String tag, String s) {
        if(!canUse) return;
        Logger.getLogger(tag).warning(s);
    }

    public static void d(String tag, String s) {
        if(!canUse) return;
        Logger.getLogger(tag).fine(s);
    }

    public static String formatTime(long time) {
        try{
            if(time<=0){
                return String.valueOf(time);
            }
            return com.smartian.v2.utils.ParserTime.format("yyyy-MM-dd HH:mm:ss").format(time);
        }catch (Exception e){
            e.printStackTrace();
        }
        return "";
    }
}
