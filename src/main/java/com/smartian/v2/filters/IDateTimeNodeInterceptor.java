package com.smartian.v2.filters;


import com.smartian.v2.AbstractTextParser;
import com.smartian.v2.model.DateTimeNode;

import java.util.List;

/**
 * Created by tianweitong on 2020/4/10.
 */

public interface IDateTimeNodeInterceptor {

    List<DateTimeNode>  handleOnIntercept(AbstractTextParser textParser, int repeatType, List<DateTimeNode> dateTimeNodes);

    boolean isSupportedRepeatType(int repeatType);
}
