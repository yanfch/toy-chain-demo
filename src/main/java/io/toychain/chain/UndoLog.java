package io.toychain.chain;

import java.util.HashMap;
import java.util.Map;

/**
 * @author yanfucheng created on 2025-12-29
 */
public class UndoLog {

    public final Map<String, Long> balanceBefore = new HashMap<>();
    public final Map<String, Long> nonceBefore = new HashMap<>();

}
