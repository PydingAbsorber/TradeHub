package com.pyding.trade_hub.client;

import com.pyding.trade_hub.Game;
import com.pyding.trade_hub.server.Market;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

final class ClientPackets {
    private static ByteArrayOutputStream pending;

    static void open() {
        Game.request(Market.request("open",new UUID(0,0),0,0,0,"",false,0));
    }

    static void accept(byte[] bytes) {
        if (bytes.length==0) return;
        int flags=bytes[0];
        BookScreen current=BookScreen.current();
        if (flags==4) {
            if (current!=null) current.screen.showNotice(new String(bytes,1,bytes.length-1,StandardCharsets.UTF_8));
            return;
        }
        if ((flags & 1)!=0) pending=new ByteArrayOutputStream();
        if (pending==null) return;
        pending.write(bytes,1,bytes.length-1);
        if ((flags & 2)==0) return;
        try {
            Market.Snapshot data=new Market.Snapshot(new DataInputStream(new ByteArrayInputStream(pending.toByteArray())));
            if (current!=null) current.screen.applySnapshot(data);
            else if (data.open) BookScreen.show(data);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally { pending=null; }
    }
}
