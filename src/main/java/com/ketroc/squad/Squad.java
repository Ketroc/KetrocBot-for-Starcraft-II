package com.ketroc.squad;

import java.util.UUID;

public class Squad {
    public String squadId;

    public Squad() {
        squadId = UUID.randomUUID().toString();
    }
}
