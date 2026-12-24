package com.pyding.trade_hub.server;

import com.pyding.trade_hub.Game;
import com.pyding.trade_hub.config.TradeConfig;
import net.minecraft.item.ItemStack;
import java.io.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.net.*;
import java.nio.charset.StandardCharsets;

import static com.pyding.trade_hub.Stacks.*;

/** One market per overworld. All mutations and inventory checks run on the server thread. */
public final class Market {
    public static final UUID BOT = UUID.nameUUIDFromBytes("trade_hub:testing:Bot".getBytes(StandardCharsets.UTF_8));
    private final Map<UUID, TradeRecord> listings = new LinkedHashMap<>();
    private final Map<UUID, List<ItemStack>> mail = new HashMap<>();
    private final Set<UUID> recipients = new HashSet<>(), banned = new HashSet<>();
    private final Set<String> names = new HashSet<>();
    private final Map<UUID,Game> viewers = new HashMap<>();
    private final Runnable dirty;
    private long lastTick, refresh;
    private volatile Set<String> premium = Collections.emptySet();

    public Market(Runnable dirty) { this.dirty = dirty; }

    public static final class TradeRecord {
        public UUID id, owner, leader;
        public String ownerName, leaderName = "";
        public ItemStack offered, wanted;
        public int offeredCount, wantedCount, highestBid;
        public long endsAt;
        public boolean enabled = true, auction;

        TradeRecord(UUID owner, String name, ItemStack offer, int amount, ItemStack want, int price, int minutes) {
            this.id = UUID.randomUUID();
            this.owner = owner;
            this.ownerName = name;
            this.offered = copy(offer, 1);
            this.wanted = copy(want, 1);
            this.offeredCount = amount;
            this.wantedCount = price;
            this.auction = minutes > 0;
            this.endsAt = auction ? System.currentTimeMillis() + minutes * 60000L : 0;
        }

        TradeRecord(DataInput in) throws IOException {
            id = uuid(in);
            owner = uuid(in);
            ownerName = in.readUTF();
            offered = readStack(in);
            offeredCount = in.readInt();
            wanted = readStack(in);
            wantedCount = in.readInt();
            enabled = in.readBoolean();
            endsAt = in.readLong();
            auction = endsAt != 0;
            if (in.readBoolean()) {
                leader = uuid(in);
                leaderName = in.readUTF();
                highestBid = in.readInt();
            }
        }

        void write(DataOutput out) throws IOException {
            uuid(out, id);
            uuid(out, owner);
            out.writeUTF(ownerName);
            writeStack(out, offered);
            out.writeInt(offeredCount);
            writeStack(out, wanted);
            out.writeInt(wantedCount);
            out.writeBoolean(enabled);
            out.writeLong(endsAt);
            out.writeBoolean(leader != null);
            if (leader != null) {
                uuid(out, leader);
                out.writeUTF(leaderName);
                out.writeInt(highestBid);
            }
        }
    }

    public static final class Snapshot {
        public final UUID self;
        public final int mine, limit, mail;
        public final long serverTime;
        public final boolean open;
        public final List<TradeRecord> records = new ArrayList<>();

        public Snapshot(DataInput in) throws IOException {
            self = uuid(in);
            mine = in.readInt();
            limit = in.readInt();
            mail = in.readInt();
            serverTime = in.readLong();
            open = in.readBoolean();
            for (int n = in.readInt(); n > 0; n--) records.add(new TradeRecord(in));
        }
    }

    private static void uuid(DataOutput out, UUID id) throws IOException {
        out.writeLong(id.getMostSignificantBits());
        out.writeLong(id.getLeastSignificantBits());
    }
    private static UUID uuid(DataInput in) throws IOException {
        return new UUID(in.readLong(), in.readLong());
    }

    private void writeListings(DataOutput out) throws IOException {
        out.writeInt(listings.size());
        for (TradeRecord record : listings.values()) record.write(out);
    }

    public byte[] save() {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bytes);
            out.writeInt(1);
            writeListings(out);
            out.writeInt(mail.size());
            for (Map.Entry<UUID,List<ItemStack>> entry : mail.entrySet()) {
                uuid(out, entry.getKey());
                out.writeInt(entry.getValue().size());
                for (ItemStack item : entry.getValue()) writeStack(out, item);
            }
            for (Set<UUID> set : Arrays.asList(recipients,banned)) {
                out.writeInt(set.size());
                for (UUID id : set) uuid(out, id);
            }
            out.writeInt(names.size());
            for (String name : names) out.writeUTF(name);
            return bytes.toByteArray();
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    public void load(byte[] bytes) {
        if (bytes.length == 0) return;
        try {
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes));
            if (in.readInt() != 1) throw new IOException("Unknown Trade Hub format");
            for (int n = in.readInt(); n > 0; n--) {
                TradeRecord record = new TradeRecord(in);
                listings.put(record.id, record);
            }
            for (int n = in.readInt(); n > 0; n--) {
                List<ItemStack> box = new ArrayList<>();
                mail.put(uuid(in), box);
                for (int j = in.readInt(); j > 0; j--) box.add(readStack(in));
            }
            for (Set<UUID> set : Arrays.asList(recipients,banned))
                for (int n = in.readInt(); n > 0; n--) set.add(uuid(in));
            for (int n = in.readInt(); n > 0; n--) names.add(in.readUTF());
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    private int mine(UUID owner) {
        int n = 0;
        for (TradeRecord r : listings.values()) if (owner.equals(r.owner)) n++;
        return n;
    }
    private int limit(Game p) {
        return TradeConfig.MAX_LISTINGS.get() * (premium.contains(p.name.toLowerCase(Locale.ROOT)) ? 2 : 1);
    }

    public void login(Game p) {
        if (recipients.add(p.id)) { p.giveBook(); dirty.run(); }
    }
    public void logout(Game p) { viewers.remove(p.id); }
    public void open(Game p) {
        viewers.put(p.id, p);
        snapshot(p, true, serializeListings());
    }

    private byte[] serializeListings() {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            writeListings(new DataOutputStream(bytes));
            return bytes.toByteArray();
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    private void snapshot(Game p, boolean open, byte[] records) {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bytes);
            uuid(out,p.id);
            out.writeInt(mine(p.id));
            out.writeInt(limit(p));
            out.writeInt(mail.getOrDefault(p.id, Collections.emptyList()).size());
            out.writeLong(System.currentTimeMillis());
            out.writeBoolean(open);
            out.write(records);
            byte[] data = bytes.toByteArray();
            for (int start=0; start<data.length; start+=24000) {
                int size = Math.min(24000, data.length-start);
                byte[] packet = new byte[size+1];
                packet[0] = (byte)((start==0 ? 1 : 0) | (start+size==data.length ? 2 : 0));
                System.arraycopy(data,start,packet,1,size);
                p.send(packet);
            }
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
    private void broadcast() {
        dirty.run();
        if (viewers.isEmpty()) return;
        byte[] records = serializeListings();
        for (Game p : viewers.values()) snapshot(p,false,records);
    }
    private static void notice(Game p, String key) {
        p.send(("\004message.trade_hub."+key).getBytes(StandardCharsets.UTF_8));
    }

    public static byte[] request(String action, UUID id, int slot, int amount, int price, String wanted, boolean auction, int minutes) {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bytes);
            out.writeUTF(action);
            uuid(out, id);
            out.writeInt(slot);
            out.writeInt(amount);
            out.writeInt(price);
            out.writeUTF(wanted);
            out.writeBoolean(auction);
            out.writeInt(minutes);
            return bytes.toByteArray();
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    private void queue(UUID owner, ItemStack stack, int amount) {
        List<ItemStack> box = mail.computeIfAbsent(owner,k -> new ArrayList<>());
        while (amount > 0) {
            int n = Math.min(amount, Math.max(1,stack.getMaxStackSize()));
            box.add(copy(stack,n));
            amount -= n;
        }
    }
    private boolean valid(int n) { return n > 0 && n <= TradeConfig.MAX_AMOUNT.get(); }

    private boolean remove(Game p, ItemStack template, int amount) {
        int available = 0;
        for (int i=0;i<36;i++) if (same(template,p.get(i))) available += count(p.get(i));
        if (available < amount) { notice(p,"insufficient"); return false; }
        for (int i=0;i<36 && amount>0;i++) {
            ItemStack stack = p.get(i);
            if (!same(template,stack)) continue;
            int n = Math.min(amount,count(stack));
            p.set(i,copy(stack,count(stack)-n));
            amount -= n;
        }
        return true;
    }

    private void claim(Game p) {
        List<ItemStack> box = mail.get(p.id);
        if (box==null) return;
        ItemStack[] inventory = new ItemStack[36];
        for (int i=0;i<36;i++) inventory[i]=p.get(i);
        for (ItemStack stack : box) {
            int remaining = count(stack);
            for (int pass=0;pass<2;pass++) for (int i=0;i<36 && remaining>0;i++) {
                ItemStack old = inventory[i];
                if (pass==0 ? !same(old,stack) : !empty(old)) continue;
                int n = Math.min(remaining,stack.getMaxStackSize()-count(old));
                if (n>0) { inventory[i]=copy(stack,count(old)+n); remaining-=n; }
            }
            if (remaining>0) { notice(p,"full"); return; }
        }
        for (int i=0;i<36;i++) p.set(i,inventory[i]);
        mail.remove(p.id);
        dirty.run();
        snapshot(p,false,serializeListings());
    }

    public void handle(Game p, byte[] bytes) {
        if (bytes.length>1024) return;
        try {
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes));
            String op=in.readUTF();
            UUID id=uuid(in);
            int slot=in.readInt(), amount=in.readInt(), price=in.readInt();
            String wanted=in.readUTF();
            boolean auction=in.readBoolean();
            int minutes=in.readInt();
            TradeRecord r=listings.get(id);
            if ("open".equals(op)) { open(p); return; }
            if ("close".equals(op)) { logout(p); return; }
            if ("claim".equals(op)) { claim(p); return; }
            if ("toggle".equals(op) || "delete".equals(op)) {
                if (r==null || !p.id.equals(r.owner)) return;
                if ("toggle".equals(op)) r.enabled=!r.enabled;
                else { listings.remove(id); cancel(r); }
                broadcast();
                return;
            }
            if (banned.contains(p.id) || names.contains(p.name.toLowerCase(Locale.ROOT))) {
                notice(p,"banned"); return;
            }
            if ("create".equals(op)) {
                if (mine(p.id)>=limit(p)) { notice(p,"limit"); return; }
                if (slot<0 || slot>=36 || empty(p.get(slot))) { notice(p,"select_offer"); return; }
                if (!valid(amount) || !valid(price)) { notice(p,"invalid_amount"); return; }
                if (auction && (minutes<1 || minutes>10080)) { notice(p,"invalid_duration"); return; }
                ItemStack want=lookup(wanted);
                if (empty(want)) { notice(p,"invalid_item"); return; }
                ItemStack offer=copy(p.get(slot),1);
                if (!remove(p,offer,amount)) return;
                TradeRecord record=new TradeRecord(p.id,p.name,offer,amount,want,price,auction?minutes:0);
                listings.put(record.id,record);
                broadcast();
                notice(p,"created");
                return;
            }
            if (r==null || !r.enabled || r.owner.equals(p.id)) { notice(p,"invalid"); return; }
            if ("buy".equals(op) && !r.auction) {
                if (!remove(p,r.wanted,r.wantedCount)) return;
                listings.remove(id);
                queue(r.owner,r.wanted,r.wantedCount);
                queue(p.id,r.offered,r.offeredCount);
                broadcast();
                notice(p,"traded");
            } else if ("bid".equals(op) && r.auction && valid(amount) && amount>r.highestBid
                    && amount>=r.wantedCount && r.endsAt>System.currentTimeMillis()) {
                if (!remove(p,r.wanted,amount)) return;
                if (r.leader!=null) queue(r.leader,r.wanted,r.highestBid);
                r.leader=p.id;
                r.leaderName=p.name;
                r.highestBid=amount;
                broadcast();
                notice(p,"bid_placed");
            } else notice(p,"invalid");
        } catch (IOException ignored) { }
    }

    private void cancel(TradeRecord r) {
        if (!BOT.equals(r.owner)) queue(r.owner,r.offered,r.offeredCount);
        if (r.leader!=null) queue(r.leader,r.wanted,r.highestBid);
    }

    public void tick() {
        long now=System.currentTimeMillis();
        if (now-lastTick<1000) return;
        lastTick=now;
        boolean changed=false;
        Iterator<TradeRecord> it=listings.values().iterator();
        while (it.hasNext()) {
            TradeRecord r=it.next();
            if (!r.auction || r.endsAt>now) continue;
            if (r.leader==null) queue(r.owner,r.offered,r.offeredCount);
            else {
                queue(r.leader,r.offered,r.offeredCount);
                queue(r.owner,r.wanted,r.highestBid);
            }
            it.remove();
            changed=true;
        }
        if (changed) broadcast();
        String url=TradeConfig.PREMIUM_URL.get();
        if (url.isEmpty() || now-refresh<TradeConfig.PREMIUM_REFRESH_MINUTES.get()*60000L) return;
        refresh=now;
        CompletableFuture.runAsync(() -> {
            try {
                URL target=new URL(url);
                if (!"https".equals(target.getProtocol()) || !"raw.githubusercontent.com".equalsIgnoreCase(target.getHost())) return;
                HttpURLConnection connection=(HttpURLConnection)target.openConnection();
                connection.setConnectTimeout(5000);
                connection.setReadTimeout(8000);
                connection.setInstanceFollowRedirects(false);
                if (connection.getResponseCode()!=200) return;
                try (BufferedReader reader=new BufferedReader(new InputStreamReader(connection.getInputStream(),StandardCharsets.UTF_8))) {
                    Set<String> updated=new HashSet<>();
                    int size=0;
                    for (String line;(line=reader.readLine())!=null;) {
                        size+=line.length()+1;
                        if (size>100000) return;
                        if (line.trim().matches("[a-zA-Z0-9_]{3,16}")) updated.add(line.trim().toLowerCase(Locale.ROOT));
                    }
                    premium=updated;
                } finally { connection.disconnect(); }
            } catch (IOException ignored) { }
        });
    }

    public interface Reply { void send(String key,Object... args); }

    public void command(String[] args, Reply reply) {
        if (args.length==0) return;
        if ("createTestingTrades".equals(args[0]) && args.length>=2) {
            int amount;
            try { amount=Integer.parseInt(args[1]); } catch (NumberFormatException e) { return; }
            if (amount<1 || amount>1000) return;
            boolean auction=args.length>2 && Boolean.parseBoolean(args[2]);
            String[] items={"diamond","iron_ingot","emerald","gold_ingot","apple","redstone","quartz","obsidian"};
            Random random=new Random();
            for(int i=0;i<amount;i++) {
                int index=random.nextInt(items.length);
                TradeRecord r=new TradeRecord(BOT,"Bot",lookup("minecraft:"+items[index]),1+random.nextInt(64),
                    lookup("minecraft:"+items[(index+1+random.nextInt(items.length-1))%items.length]),1+random.nextInt(64),auction?1:0);
                listings.put(r.id,r);
            }
            reply.send(auction?"testing_auctions_created":"testing_created",amount);
        } else if ("clearTestingTrades".equals(args[0])) {
            for (TradeRecord r:listings.values()) cancel(r);
            reply.send("testing_cleared",listings.size());
            listings.clear();
        } else if ("ban".equals(args[0]) && args.length==2) {
            String name=args[1];
            if (!name.matches("[a-zA-Z0-9_]{3,16}")) {reply.send("invalid_nickname"); return;}
            boolean added=names.add(name.toLowerCase(Locale.ROOT));
            for (Game p:viewers.values()) if (p.name.equalsIgnoreCase(name)) {
                added|=banned.add(p.id);
                notice(p,"banned");
            }
            for (TradeRecord r:listings.values()) {
                if (r.ownerName.equalsIgnoreCase(name)) added|=banned.add(r.owner);
                if (r.leader!=null && r.leaderName.equalsIgnoreCase(name)) added|=banned.add(r.leader);
            }
            int removed=0,refunds=0;
            Iterator<TradeRecord> it=listings.values().iterator();
            while (it.hasNext()) {
                TradeRecord r=it.next();
                if (banned.contains(r.owner)) {
                    cancel(r);
                    it.remove();
                    removed++;
                } else if (r.leader!=null && banned.contains(r.leader)) {
                    queue(r.leader,r.wanted,r.highestBid);
                    r.leader=null;
                    r.leaderName="";
                    r.highestBid=0;
                    refunds++;
                }
            }
            reply.send(added?"ban_success":"ban_already",name,removed,refunds);
        } else return;
        broadcast();
    }
}
