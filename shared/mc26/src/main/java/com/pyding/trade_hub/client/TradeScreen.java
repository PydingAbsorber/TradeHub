package com.pyding.trade_hub.client;

import com.pyding.trade_hub.data.TradeRecord;
import com.pyding.trade_hub.network.TradeNetwork;
import com.pyding.trade_hub.TradeHub;

import java.util.*;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

public final class TradeScreen extends BookScreen {
    private final List<TradeRecord> records = new ArrayList<>();
    private final List<ItemStack> catalog = new ArrayList<>();
    private final List<ItemStack> catalogResults = new ArrayList<>();
    private CompoundTag data;
    private EditBox search;
    private EditBox catalogSearch;
    private EditBox offerCount;
    private EditBox wantCount;
    private EditBox duration;
    private EditBox bidCount;
    private boolean mine;
    private boolean create;
    private boolean auction;
    private boolean catalogOpen;
    private int page;
    private boolean forward;
    private boolean previousMine;
    private int catalogScroll;
    private int slot = -1;
    private int pointerX, pointerY;
    private int left;
    private int top;
    private int pw;
    private int ph;
    private int modalX;
    private int modalY;
    private int modalW;
    private int modalH;
    private int catalogX;
    private int catalogY;
    private int catalogW;
    private int catalogH;
    private String filter = "all";
    private String itemScope = "all";
    private String lastCatalogQuery = "\u0000";
    private String noticeKey;
    private String wantedId = "minecraft:diamond";
    private long noticeStarted;
    private long stampStarted;
    private int stampClickX;
    private int stampClickY;
    private boolean stampHasClick;
    private final Deque<StampClick> pendingStampClicks = new ArrayDeque<>();
    private record StampClick(String successKey, int x, int y, long createdAt) {
    }
    private UUID selected;
    private List<TradeRecord> matches;
    private boolean lastMine;
    private String lastFilter;
    private String lastScope;
    private String lastQuery;
    private long clockOffset;
    private static final Identifier COIN = Identifier.tryBuild(TradeHub.ID, "textures/gui/auction_coin.png");
    private static final java.time.format.DateTimeFormatter END_TIME =
        java.time.format.DateTimeFormatter.ofPattern("dd.MM HH:mm:ss").withZone(java.time.ZoneId.systemDefault());
    private static final int CARD_GAP = 8;
    private int pageWidth;
    private int columnsPerPage;
    private int cardWidth;
    private static final int CARD_H = 52;
    private static final int ROW_HEIGHT = CARD_H + 4;
    private static final int CONTROLS_HEIGHT = 120;
    private int pageSize;
    private int rowStep;
    private int coinFrame;
    private static final int INK = 0xff482830;
    private static final int BROWN = 0xff78402c;
    private static final int RUST = 0xffa35232;
    private static final int PAPER = 0xffe7d5b3;
    private static final int LIGHT = 0xffffedca;
    private static final int EDGE = 0xffd7b594;
    private static final int WINE = 0xffa33230;
    private static final int GREEN = 0xff398447;
    private static final int DARK_GREEN = 0xff276039;
    private static final int TURN_MS = 340;
    private long turnStarted;
    private List<TradeRecord> previousPage = List.of();
    private static final int CATALOG_COLUMNS = 9;
    private static final int CATALOG_ROWS = 5;
    private static final int CATALOG_CELL = 22;

    public TradeScreen(CompoundTag data) {
        super(Component.translatable("screen.trade_hub.title"));
        applySnapshot(data);
    }

    public void applySnapshot(CompoundTag next) {
        this.data = next;
        matches = null;
        clockOffset = next.contains("serverTime") ? next.getLongOr("serverTime", 0L) - System.currentTimeMillis() : 0;
        records.clear();
        for (Tag entry : next.getListOrEmpty("records")) {
            try {
                records.add(TradeRecord.load((CompoundTag) entry, registries()));
            } catch (RuntimeException ignored) {
            }
        }
        if (selected != null && records.stream().noneMatch(record -> record.id.equals(selected))) {
            selected = null;
        }
        if (bidCount != null) {
            updateVisibility();
        }
    }

    public void showNotice(String key) {
        if ("message.trade_hub.created".equals(key)) {
            closeCreate();
        }
        noticeKey = key;
        noticeStarted = System.currentTimeMillis();
        stampHasClick = false;
        pendingStampClicks.removeIf(click -> noticeStarted - click.createdAt() > 30000);
        if (isSuccessNotice(key)) {
            Iterator<StampClick> iterator = pendingStampClicks.iterator();
            while (iterator.hasNext()) {
                StampClick click = iterator.next();
                if (click.successKey().equals(key)) {
                    stampClickX = click.x();
                    stampClickY = click.y();
                    stampHasClick = true;
                    stampStarted = noticeStarted;
                    iterator.remove();
                    break;
                }
            }
        } else if (!pendingStampClicks.isEmpty()) {
            pendingStampClicks.removeFirst();
        }
    }

    private void rememberStampClick(String successKey, double mouseX, double mouseY) {
        if (pendingStampClicks.size() >= 16) {
            pendingStampClicks.removeFirst();
        }
        pendingStampClicks.addLast(new StampClick(successKey, (int) Math.round(mouseX), (int) Math.round(mouseY), System.currentTimeMillis()));
    }


    private Component tr(String name, Object... arguments) {
        return Component.translatable(name, arguments);
    }

    private String ts(String name, Object... arguments) {
        return tr(name, arguments).getString();
    }

    @Override
    protected void init() {
        pw = Math.min(660, width - 20) / 2 * 2;
        ph = height - 8;
        int first = page * pageSize;
        int rows = Math.max(1, (ph - CONTROLS_HEIGHT) / ROW_HEIGHT);
        pageWidth = pw / 2 - 29;
        // Leave room for both item slots, the coin and the personal controls.
        columnsPerPage = pageWidth >= 2 * 90 + CARD_GAP ? 2 : 1;
        cardWidth = columnsPerPage == 2 ? (pageWidth - CARD_GAP) / 2 : pageWidth;
        pageSize = rows * 2 * columnsPerPage;
        rowStep = (ph - CONTROLS_HEIGHT) / rows;
        page = first / pageSize;
        turnStarted = 0;
        previousPage = List.of();
        left = (width - pw) / 2;
        top = (height - ph) / 2;
        modalW = 304;
        modalH = 232;
        modalX = (width - modalW) / 2;
        modalY = (height - modalH) / 2;
        catalogW = 260;
        catalogH = 202;
        catalogX = (width - catalogW) / 2;
        catalogY = (height - catalogH) / 2;
        search = field(left + 19, top + 31, pageWidth, "screen.trade_hub.search", search == null ? "" : search.getValue());
        search.setResponder(value -> {
            page = 0;
            selected = null;
            updateVisibility();
        });
        offerCount = field(modalX + 86, modalY + 69, 56, "screen.trade_hub.amount", offerCount == null ? "1" : offerCount.getValue());
        wantCount = field(modalX + 236, modalY + 69, 56, "screen.trade_hub.amount", wantCount == null ? "1" : wantCount.getValue());
        duration = field(modalX + 236, modalY + 92, 56, "screen.trade_hub.duration", duration == null ? "60" : duration.getValue());
        bidCount = field(left + pw / 2 - 74, top + ph - 65, 62, "screen.trade_hub.bid", bidCount == null ? "1" : bidCount.getValue());
        catalogSearch = field(catalogX + 16, catalogY + 35, 228, "screen.trade_hub.catalog_search", catalogSearch == null ? "" : catalogSearch.getValue());
        updateVisibility();
    }

    private EditBox field(int x, int y, int w, String key, String value) {
        EditBox box = new EditBox(font, x + 4, y + 5, w - 8, 12, tr(key));
        box.setBordered(false);
        box.setTextColor(LIGHT);
        box.setHint(tr(key));
        box.setValue(value);
        addRenderableWidget(box);
        return box;
    }

    private void updateVisibility() {
        search.visible = !create;
        offerCount.visible = create && !catalogOpen;
        wantCount.visible = create && !catalogOpen;
        duration.visible = create && auction && !catalogOpen;
        bidCount.visible = !create && !mine && selectedAuction() != null;
        catalogSearch.visible = create && catalogOpen;
        if (getFocused() instanceof EditBox box && !box.visible) setFocused(null);
        if (catalogOpen) {
            setFocused(catalogSearch);
        }
    }

    private TradeRecord selectedAuction() {
        if (selected == null) return null;
        for (TradeRecord r : currentPage()) {
            if (r.id.equals(selected) && r.auction && remaining(r) > 0) return r;
        }
        return null;
    }

    private int number(String value, int fallback) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private void action(String command, UUID id, int amount) {
        TradeNetwork.send(TradeNetwork.request(command, id, slot, amount, number(wantCount.getValue(), 0), wantedId, new CompoundTag(), auction, number(duration.getValue(), 0)));
    }

    private void playClick() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(TradeHub.BUTTON_SOUND.get(), 1.0f));
        }
    }

    private boolean hit(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private record ClickArea(int x, int y, int width, int height) {
    }

    private boolean hit(double mx, double my, ClickArea area) {
        return hit(mx, my, area.x(), area.y(), area.width(), area.height());
    }

    private ClickArea tabArea(boolean personal) {
        int w = Math.min(106, pw / 2 - 30);
        return new ClickArea(left + 27 + (personal ? w + 4 : 0), top, w, 20);
    }

    private ClickArea scopeButtonArea() {
        return new ClickArea(left + pw / 2 + 10, top + 30, (pageWidth - 4) / 2, 21);
    }

    private ClickArea filterButtonArea() {
        int offset = (pageWidth - 4) / 2 + 4;
        return new ClickArea(left + pw / 2 + 10 + offset, top + 30, pageWidth - offset, 21);
    }

    private void filterButton(GuiGraphicsExtractor g, String key, ClickArea area) {
        String title = ts(key);
        button(g, BROWN, font.width(title) <= area.width - 8 ? title : ts(key + ".short"), area);
    }

    private ClickArea previousButtonArea() {
        return new ClickArea(left + 19, top + ph - 44, 21, 21);
    }

    private ClickArea nextButtonArea() {
        return new ClickArea(left + pw - 40, top + ph - 44, 21, 21);
    }

    private ClickArea createButtonArea() {
        return new ClickArea(left + pw / 2 - 10 - Math.min(106, pageWidth - 25), top + ph - 44, Math.min(106, pageWidth - 25), 21);
    }

    private ClickArea claimButtonArea() {
        return new ClickArea(left + pw / 2 + 10, top + ph - 44, Math.min(106, pageWidth - 25), 21);
    }

    private ClickArea cardArea(int position) {
        int column = position % (2 * columnsPerPage);
        int row = position / (2 * columnsPerPage);
        int x = left + 19 + column / columnsPerPage * (pw / 2 - 9)
            + column % columnsPerPage * (pageWidth - cardWidth);
        return new ClickArea(x, top + 54 + (rowStep - ROW_HEIGHT) / 2 + row * rowStep, cardWidth, CARD_H);
    }

    private ClickArea toggleButtonArea(ClickArea card) {
        return new ClickArea(card.x + cardWidth - 23, card.y + 4, 19, 19);
    }

    private ClickArea deleteButtonArea(ClickArea card) {
        return new ClickArea(card.x + cardWidth - 23, card.y + 28, 19, 19);
    }

    private ClickArea bidButtonArea() {
        return new ClickArea(left + pw / 2 + 10, top + ph - 66, Math.min(122, pageWidth), 19);
    }

    private ClickArea createCloseButtonArea() {
        return new ClickArea(modalX + 275, modalY + 7, 21, 21);
    }

    private ClickArea createModeButtonArea() {
        return new ClickArea(modalX + 12, modalY + 90, 108, 22);
    }

    private ClickArea publishButtonArea() {
        return new ClickArea(modalX + 67, modalY + 202, 170, 22);
    }

    private ClickArea catalogCloseButtonArea() {
        return new ClickArea(catalogX + 231, catalogY + 7, 21, 21);
    }

    private ClickArea catalogUpButtonArea() {
        return new ClickArea(catalogX + 221, catalogY + 61, 21, 21);
    }

    private ClickArea catalogDownButtonArea() {
        return new ClickArea(catalogX + 221, catalogY + 147, 21, 21);
    }

    private void label(GuiGraphicsExtractor g, String value, int cx, int y, int max, int color) {
        if (font.width(value) > max && value.chars().allMatch(Character::isDigit)) {
            float scale = (float) max / font.width(value);
            g.pose().pushMatrix();
            g.pose().translate(cx - max / 2, y + 4 * (1 - scale));
            g.pose().scale(scale, scale);
            g.text(font, value, 0, 0, color, false);
            g.pose().popMatrix();
            return;
        }
        if (font.width(value) > max) value = font.plainSubstrByWidth(value, max - font.width("...")) + "...";
        g.text(font, value, cx - font.width(value) / 2, y, color, false);
    }

    private void rect(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
        if (w > 0 && h > 0) g.fill(x, y, x + w, y + h, color);
    }

    private void cut(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
        rect(g, x + 2, y, w - 4, h, color);
        rect(g, x, y + 2, w, h - 4, color);
        rect(g, x + 1, y + 1, w - 2, h - 2, color);
    }

    private void paper(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        cut(g, x, y + 3, w, h - 3, 0xff42232a);
        cut(g, x + 1, y + 1, w - 2, h - 4, 0xff87432e);
        cut(g, x + 4, y, w - 8, h - 6, 0xffb7815f);
        cut(g, x + 5, y, w - 10, h - 8, 0xffd7ae87);
        cut(g, x + 6, y + 1, w - 12, h - 11, PAPER);
        rect(g, x + 9, y + 1, w - 18, 1, LIGHT);
        rect(g, x + 8, y + h - 8, w - 16, 1, LIGHT);
        for (int dx : new int[]{8, w - 10}) {
            rect(g, x + dx, y + 5, 2, 2, EDGE);
            rect(g, x + dx, y + h - 15, 2, 2, EDGE);
        }
    }

    private void panel(GuiGraphicsExtractor g, int x, int y, int w, int h, String heading) {
        paper(g, x, y, w, h + 4);
        rect(g, x + 16, y + 27, w - 32, 1, EDGE);
        label(g, heading, x + w / 2, y + 13, w - 74, INK);
    }

    private void inset(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean active) {
        rect(g, x, y, w, h, active ? GREEN : EDGE);
        rect(g, x + 1, y + 1, w - 2, h - 2, active ? LIGHT : 0xfff4dfba);
        rect(g, x + 1, y + h - 1, w - 2, 1, active ? GREEN : 0xffaf7958);
    }

    private void button(GuiGraphicsExtractor g, int color, String title, ClickArea a) {
        int x = a.x, y = a.y, w = a.width, h = a.height;
        boolean hot = color != EDGE && hit(pointerX, pointerY, a);
        cut(g, x, y, w, h, INK);
        cut(g, x + 1, y + 1, w - 2, h - 3, color);
        rect(g, x + 3, y + 1, w - 6, 1, hot ? LIGHT : 0x55fff1bd);
        if (hot) cut(g, x + 1, y + 1, w - 2, h - 3, 0x20fff1bd);
        int cx = x + w / 2, cy = y + h / 2;
        switch (title) {
            case "◀", "▶" -> {
                int direction = title.equals("◀") ? 1 : -1;
                for (int i = 0; i < 5; i++) {
                    rect(g, cx + (i - 2) * direction, cy - i, 1, i * 2 + 1, LIGHT);
                }
            }
            case "▲", "▼" -> {
                int direction = title.equals("▲") ? 1 : -1;
                for (int i = 0; i < 5; i++) {
                    rect(g, cx - i, cy + (i - 2) * direction, i * 2 + 1, 1, LIGHT);
                }
            }
            case "×" -> {
                for (int i = -3; i <= 3; i++) {
                    rect(g, cx + i - 1, cy + i, 3, 1, LIGHT);
                    rect(g, cx - i - 1, cy + i, 3, 1, LIGHT);
                }
            }
            case "✓" -> {
                for (int i = 0; i < 4; i++) rect(g, cx - 4 + i, cy - 1 + i, 2, 2, LIGHT);
                for (int i = 0; i < 6; i++) rect(g, cx - 2 + i, cy + 2 - i, 2, 2, LIGHT);
            }
            case "–" -> rect(g, cx - 4, cy - 1, 9, 3, LIGHT);
            default -> label(g, title, cx, cy - 4, w - 8, LIGHT);
        }
    }

    private void tab(GuiGraphicsExtractor g, boolean personal) {
        ClickArea a = tabArea(personal);
        boolean active = personal == mine;
        int y = a.y + (active ? 0 : 3);
        cut(g, a.x, y, a.width, 20, INK);
        cut(g, a.x + 1, y + 1, a.width - 2, 19, active ? GREEN : hit(pointerX, pointerY, a) ? RUST : BROWN);
        rect(g, a.x + 3, y + 1, a.width - 6, 1, 0x55fff1bd);
        label(g, ts(personal ? "screen.trade_hub.mine" : "screen.trade_hub.public"), a.x + a.width / 2, y + 7, a.width - 8, LIGHT);
    }

    // Coordinates in the reference's four-pixel grid. Only plain strips stretch.
    private static final Identifier LEDGER = Identifier.tryBuild(TradeHub.ID, "textures/gui/ledger.png");
    private static final int[] BOOK_X = {0, 68, 69, 199, 200, 259, 269};
    private static final int[] BOOK_Y = {0, 22, 23, 121, 122, 163};

    private void book(GuiGraphicsExtractor g) {
        tab(g, false);
        tab(g, true);
        int cx = left + pw / 2, right = left + pw;
        int y = top + 20, bottom = top + ph + 3;
        int middle = (y + bottom - 98) / 2;
        int[] xs = {left, left + 68, cx - 65, cx + 65, right - 68, right - 9, right + 1};
        int[] ys = {y, y + 22, middle, middle + 98, bottom - 41, bottom};
        for (int j = 0; j < ys.length - 1; j++) {
            for (int i = 0; i < xs.length - 1; i++) {
                // Use a plain strip of the binding for the right edge between the corners.
                int sourceHeight = BOOK_X[i] == 259 && BOOK_Y[j] == 23 ? 1 : BOOK_Y[j + 1] - BOOK_Y[j];
                g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, LEDGER, xs[i], ys[j],
                    176 + BOOK_X[i] * 4, 144 + BOOK_Y[j] * 4, xs[i + 1] - xs[i], ys[j + 1] - ys[j],
                    (BOOK_X[i + 1] - BOOK_X[i]) * 4, sourceHeight * 4, 1396, 832);
            }
        }
    }

    private void turnPage(GuiGraphicsExtractor g, long elapsed) {
        int cx = left + pw / 2, y = top + 21, h = ph - 38;
        double t = elapsed / (double) TURN_MS;
        int direction = forward ? 1 : -1;
        int reach = (int) ((pw / 2 - 7) * Math.cos(Math.PI * t)) * direction;
        int lift = (int) (Math.sin(Math.PI * t) * 17);
        int oldX = forward ? left + 19 : cx + 9;
        int oldRight = forward ? cx - 9 : left + pw - 19;
        int startX = forward ? oldX : Math.max(oldX, cx + reach);
        int endX = forward ? Math.min(oldRight, cx + reach) : oldRight;
        if (endX > startX) {
            g.enableScissor(startX, top + 53, endX, top + ph - 69);
            g.pose().pushMatrix();
            g.nextStratum();
            rect(g, startX, top + 53, endX - startX, ph - 122, PAPER);
            for (int i = 0; i < previousPage.size(); i++) {
                if ((i / columnsPerPage % 2 == 0) != forward) continue;
                drawCard(g, previousPage.get(i), cardArea(i), -1, -1, previousMine);
            }
            g.pose().popMatrix();
            g.disableScissor();
        }
        g.pose().pushMatrix();
        g.nextStratum();
        int landing = t > 0.5 ? (int) (reach * (2 * t - 1) * (2 * t - 1)) : 0;
        for (int i = 0; i < 24; i++) {
            int start = landing + (reach - landing) * i / 24;
            int end = landing + (reach - landing) * (i + 1) / 24;
            int x = cx + Math.min(start, end), w = Math.abs(end - start);
            int rise = lift * i / 24;
            int shade = i < 3 ? EDGE : i < 9 ? 0xffdfbf96 : i < 20 ? PAPER : LIGHT;
            rect(g, x, y - rise, w, h + rise / 2, shade);
            rect(g, x, y - rise, w, 1, EDGE);
            rect(g, x, y + h - rise + rise / 2, w, 1, EDGE);
        }
        rect(g, cx + reach, y - lift, 2, h + lift / 2, 0xffac7650);
        g.pose().popMatrix();
    }


    private boolean isSuccessNotice(String key) {
        return "message.trade_hub.created".equals(key)
            || "message.trade_hub.traded".equals(key)
            || "message.trade_hub.bid_placed".equals(key);
    }

    private boolean matchesItemSearch(ItemStack item, String query) {
        Identifier id = BuiltInRegistries.ITEM.getKey(item.getItem());
        if (query.startsWith("@")) {
            String namespace = query.substring(1).trim();
            return !namespace.isEmpty() && id.getNamespace().toLowerCase(Locale.ROOT).contains(namespace);
        }
        return item.getHoverName().getString().toLowerCase(Locale.ROOT).contains(query)
            || id.toString().toLowerCase(Locale.ROOT).contains(query);
    }

    private List<TradeRecord> filtered() {
        String raw = search.getValue();
        if (matches != null && mine == lastMine && filter.equals(lastFilter) && itemScope.equals(lastScope)
            && raw.equals(lastQuery)) return matches;
        lastMine = mine;
        lastFilter = filter;
        lastScope = itemScope;
        lastQuery = raw;
        List<TradeRecord> result = new ArrayList<>();
        String query = raw.trim().toLowerCase(Locale.ROOT);
        UUID self = data.contains("self") ? data.read("self", net.minecraft.core.UUIDUtil.CODEC).orElseThrow() : new UUID(0, 0);
        for (TradeRecord record : records) {
            if (mine != record.owner.equals(self)) continue;
            if (!mine && !record.enabled) continue;
            if (filter.equals("auction") && !record.auction) continue;
            if (filter.equals("trade") && record.auction) continue;
            if (!query.isEmpty()) {
                boolean found = switch (itemScope) {
                    case "offered" -> matchesItemSearch(record.offered, query);
                    case "wanted" -> matchesItemSearch(record.wanted, query);
                    default -> matchesItemSearch(record.offered, query) || matchesItemSearch(record.wanted, query)
                        || (!query.startsWith("@") && record.ownerName.toLowerCase(Locale.ROOT).contains(query));
                };
                if (!found) continue;
            }
            result.add(record);
        }
        matches = result;
        return matches;
    }

    private int pageCount() {
        return Math.max(1, (filtered().size() + pageSize - 1) / pageSize);
    }

    private List<TradeRecord> currentPage() {
        List<TradeRecord> list = filtered();
        page = Math.min(page, pageCount() - 1);
        int first = page * pageSize;
        return list.subList(first, Math.min(first + pageSize, list.size()));
    }

    private void startTurn(boolean toRight) {
        previousPage = List.copyOf(currentPage());
        previousMine = mine;
        forward = toRight;
        turnStarted = System.currentTimeMillis();
        selected = null;
        setFocused(null);
        playClick();
    }

    private void changePage(int delta) {
        int target = page + delta;
        if (target < 0 || target >= pageCount()) return;
        startTurn(delta > 0);
        page = target;
        updateVisibility();
    }

    private long remaining(TradeRecord record) {
        return Math.max(0, record.endsAt - System.currentTimeMillis() - clockOffset);
    }

    private static String twoDigits(long n) {
        return n < 10 ? "0" + n : Long.toString(n);
    }

    private static String countdown(long millis) {
        long seconds = (millis + 999) / 1000;
        return twoDigits(seconds / 3600) + ":" + twoDigits(seconds / 60 % 60) + ":" + twoDigits(seconds % 60);
    }

    private void drawCard(GuiGraphicsExtractor g, TradeRecord record, ClickArea card, int mx, int my, boolean personal) {
        int x = card.x, y = card.y, w = cardWidth - (personal ? 23 : 0);
        int price = record.auction ? Math.max(record.wantedCount, record.highestBid + 1) : record.wantedCount;
        boolean enough = available(record.wanted) >= price;
        boolean chosen = record.id.equals(selected);
        boolean hot = hit(mx, my, card);
        if (chosen || hot) cut(g, x, y, cardWidth, CARD_H, chosen ? 0xffc8d4ae : LIGHT);
        rect(g, x, y + CARD_H - 1, cardWidth, 1, chosen ? GREEN : EDGE);
        int mid = x + w / 2;
        int leftItem = x + 5, rightItem = x + w - 21;
        boolean compact = w < 102;
        int itemY = y + (compact ? 5 : 10);
        int infoY = y + (compact ? 39 : 36);
        inset(g, leftItem - 3, itemY - 3, 22, 22, false);
        inset(g, rightItem - 3, itemY - 3, 22, 22, false);
        g.item(record.wanted, leftItem, itemY);
        g.item(record.offered, rightItem, itemY);
        int current = record.auction ? Math.max(record.highestBid, record.wantedCount) : record.wantedCount;
        int space = compact ? 26 : w / 2 - 33;
        int offset = compact ? 13 : 24 + space / 2;
        int countY = compact ? y + 26 : itemY + 4;
        label(g, String.valueOf(current), x + offset, countY, space, enough || personal ? DARK_GREEN : WINE);
        label(g, String.valueOf(record.offeredCount), x + w - offset, countY, space, INK);
        if (record.auction) {
            g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, COIN, mid - 8, itemY, coinFrame * 16, 0, 16, 16, 80, 16);
        } else {
            label(g, "→", mid, itemY + 4, 18, BROWN);
        }
        int nameArea = w;
        long time = remaining(record);
        if (record.auction) {
            String timer = countdown(time);
            int timerWidth = font.width(timer);
            nameArea = personal && w < 112 ? 0 : w - timerWidth - 10;
            g.text(font, timer, x + (nameArea == 0 ? (w - timerWidth) / 2 : w - timerWidth - 4), infoY, time <= 60000 ? WINE : DARK_GREEN, false);
        }
        if (nameArea > 0) {
            int nameWidth = Math.min(nameArea - 17, font.width(record.ownerName));
            PlayerFaceExtractor.extractRenderState(g, face(record), x + (nameArea - nameWidth) / 2 - 6, infoY, 8);
            label(g, record.ownerName, x + nameArea / 2 + 6, infoY, nameArea - 17, BROWN);
        }
        if (record.auction && (hit(mx, my, mid - 8, itemY - 1, 16, 16) || hit(mx, my, x + nameArea, infoY - 3, w - nameArea, 14))) {
            String end = END_TIME.format(java.time.Instant.ofEpochMilli(record.endsAt));
            g.setTooltipForNextFrame(font, tr(time == 0 ? "screen.trade_hub.ended" : "screen.trade_hub.ends", end), mx, my);
        }
        if (personal) {
            button(g, record.enabled ? GREEN : BROWN, record.enabled ? "✓" : "–", toggleButtonArea(card));
            button(g, WINE, "×", deleteButtonArea(card));
            if (hit(mx, my, deleteButtonArea(card))) g.setTooltipForNextFrame(font, tr("selectWorld.delete"), mx, my);
            if (hit(mx, my, toggleButtonArea(card))) g.setTooltipForNextFrame(font, tr(record.enabled ? "options.on" : "options.off"), mx, my);
        }
        if (hit(mx, my, leftItem, itemY, 16, 16)) g.setTooltipForNextFrame(font, record.wanted, mx, my);
        if (hit(mx, my, rightItem, itemY, 16, 16)) g.setTooltipForNextFrame(font, record.offered, mx, my);
        if (!record.auction && hit(mx, my, mid - 8, itemY - 1, 16, 16)) {
            g.setTooltipForNextFrame(font, tr("screen.trade_hub.mode.trade"), mx, my);
        }
    }

    private void renderMain(GuiGraphicsExtractor g, int mx, int my) {
        book(g);
        filterButton(g, "screen.trade_hub.scope." + itemScope, scopeButtonArea());
        filterButton(g, "screen.trade_hub.filter." + filter, filterButtonArea());
        List<TradeRecord> list = currentPage();
        if (selected != null && selectedAuction() == null) {
            selected = null;
            updateVisibility();
        }
        for (int i = 0; i < list.size(); i++) {
            drawCard(g, list.get(i), cardArea(i), mx, my, mine);
        }
        if (list.isEmpty()) {
            label(g, ts("screen.trade_hub.catalog_count", 0), left + pw / 4, top + ph / 2, pageWidth, INK);
        }
        int pages = pageCount();
        button(g, page > 0 ? BROWN : EDGE, "◀", previousButtonArea());
        button(g, page + 1 < pages ? BROWN : EDGE, "▶", nextButtonArea());
        button(g, GREEN, ts("screen.trade_hub.create"), createButtonArea());
        button(g, BROWN, ts("screen.trade_hub.claim", data.getIntOr("mail", 0)), claimButtonArea());
        int pageLabelWidth = bidCount.visible ? pageWidth - 68 : pageWidth;
        label(g, (page + 1) + " / " + pages, left + 19 + pageLabelWidth / 2, top + ph - 60, pageLabelWidth, BROWN);
        if (bidCount.visible) {
            button(g, GREEN, ts("screen.trade_hub.place_bid"), bidButtonArea());
        } else {
            label(g, ts("screen.trade_hub.mine_count", data.getIntOr("mine", 0), data.getIntOr("limit", 0)), left + 3 * pw / 4, top + ph - 60, pageWidth, BROWN);
        }
    }

    private void drawInventory(GuiGraphicsExtractor g, int mx, int my) {
        int invX = modalX + 67;
        int invY = modalY + 121;
        if (minecraft == null || minecraft.player == null) return;
        for (int row = 0; row < 4; row++) {
            for (int col = 0; col < 9; col++) {
                int index = row == 3 ? col : 9 + row * 9 + col;
                int x = invX + col * 19;
                int y = invY + row * 19;
                inset(g, x, y, 18, 18, index == slot || hit(mx, my, x, y, 18, 18));
                ItemStack item = minecraft.player.getInventory().getItem(index);
                if (!item.isEmpty()) {
                    g.item(item, x + 1, y + 1);
                    g.itemDecorations(font, item, x + 1, y + 1);
                    if (hit(mx, my, x, y, 18, 18)) {
                        g.setTooltipForNextFrame(font, item, mx, my);
                    }
                }
            }
        }
    }

    private ClickArea wantedArea() {
        return new ClickArea(modalX + 160, modalY + 44, 132, 21);
    }

    private void renderCreate(GuiGraphicsExtractor g, int mx, int my) {
        int x = modalX, y = modalY;
        panel(g, x, y, modalW, modalH, ts("screen.trade_hub.create_title"));
        button(g, WINE, "×", createCloseButtonArea());
        label(g, ts("screen.trade_hub.your_item"), x + 77, y + 33, 130, INK);
        label(g, ts("screen.trade_hub.wanted_item"), x + 226, y + 33, 132, INK);
        ItemStack item = slot < 0 || minecraft.player == null ? ItemStack.EMPTY : minecraft.player.getInventory().getItem(slot);
        inset(g, x + 12, y + 44, 130, 21, false);
        if (!item.isEmpty()) g.item(item, x + 15, y + 46);
        if (item.isEmpty() && hit(mx, my, x + 12, y + 44, 130, 21)) g.setTooltipForNextFrame(font, tr("screen.trade_hub.select_item"), mx, my);
        label(g, item.isEmpty() ? "↓" : item.getHoverName().getString(), x + 86, y + 51, 103, INK);
        ItemStack wanted = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.tryParse(wantedId)));
        button(g, BROWN, "", wantedArea());
        g.item(wanted, x + 171, y + 46);
        label(g, wanted.getHoverName().getString(), x + 234, y + 51, 90, LIGHT);
        label(g, ts("screen.trade_hub.amount"), x + 47, y + 74, 70, INK);
        label(g, ts("screen.trade_hub.amount"), x + 196, y + 74, 70, INK);
        button(g, auction ? GREEN : BROWN, ts(auction ? "screen.trade_hub.mode.auction" : "screen.trade_hub.mode.trade") + " ↔", createModeButtonArea());
        if (auction) label(g, ts("screen.trade_hub.duration"), x + 178, y + 97, 110, INK);
        g.fill(x + 12, y + 115, x + 292, y + 116, EDGE);
        drawInventory(g, mx, my);
        button(g, GREEN, ts("screen.trade_hub.publish"), publishButtonArea());
    }

    private void filterCatalog() {
        String q = catalogSearch.getValue().trim().toLowerCase(Locale.ROOT);
        if (q.equals(lastCatalogQuery)) return;
        lastCatalogQuery = q;
        catalogResults.clear();
        for (ItemStack item : catalog) {
            if (q.isEmpty() || matchesItemSearch(item, q)) {
                catalogResults.add(item);
            }
        }
        catalogScroll = Math.min(catalogScroll, maxCatalogScroll());
    }

    private int maxCatalogScroll() {
        return Math.max(0, (catalogResults.size() + CATALOG_COLUMNS - 1) / CATALOG_COLUMNS - CATALOG_ROWS);
    }

    private void renderCatalog(GuiGraphicsExtractor g, int mx, int my) {
        panel(g, catalogX, catalogY, catalogW, catalogH, ts("screen.trade_hub.catalog_title"));
        button(g, WINE, "×", catalogCloseButtonArea());
        filterCatalog();
        int startX = catalogX + 16;
        int startY = catalogY + 61;
        for (int visibleIndex = 0; visibleIndex < CATALOG_ROWS * CATALOG_COLUMNS; visibleIndex++) {
            int actual = (catalogScroll * CATALOG_COLUMNS) + visibleIndex;
            if (actual >= catalogResults.size()) break;
            int col = visibleIndex % CATALOG_COLUMNS;
            int row = visibleIndex / CATALOG_COLUMNS;
            int x = startX + col * CATALOG_CELL;
            int y = startY + row * CATALOG_CELL;
            boolean hovered = hit(mx, my, x, y, 20, 20);
            inset(g, x, y, 20, 20, hovered);
            ItemStack stack = catalogResults.get(actual);
            g.item(stack, x + 2, y + 2);
            if (hovered) {
                g.setTooltipForNextFrame(font, stack, mx, my);
            }
        }
        button(g, BROWN, "▲", catalogUpButtonArea());
        button(g, BROWN, "▼", catalogDownButtonArea());
        label(g, ts("screen.trade_hub.catalog_count", catalogResults.size()), catalogX + catalogW / 2, catalogY + 181, 220, INK);
    }

    private void renderStampEffect(GuiGraphicsExtractor g) {
        if (!stampHasClick) return;
        long ms = System.currentTimeMillis() - stampStarted;
        if (ms >= 900) return;
        int x = Math.max(14, Math.min(width - 14, stampClickX));
        int y = Math.max(28, Math.min(height - 14, stampClickY));
        g.pose().pushMatrix();
        g.nextStratum();
        if (ms >= 120) {
            cut(g, x - 8, y - 8, 16, 17, 0xff67222a);
            cut(g, x - 9, y - 6, 18, 12, WINE);
            cut(g, x - 7, y - 7, 14, 14, 0xffce4935);
            cut(g, x - 6, y - 6, 12, 12, WINE);
            for (int i = 0; i < 4; i++) rect(g, x - 4 + i, y + i - 1, 2, 2, LIGHT);
            for (int i = 0; i < 6; i++) rect(g, x - 1 + i, y + 2 - i, 2, 2, LIGHT);
            if (ms < 340) {
                int d = 10 + (int) ((ms - 120) / 45);
                for (int side : new int[]{-1, 1}) {
                    rect(g, x + d * side, y - 5, 2, 2, RUST);
                    rect(g, x + (d - 2) * side, y + 7, 2, 2, RUST);
                }
            }
        }
        if (ms < 260) {
            int base = y + 3 - (int) Math.max(0, Math.max(120 - ms, ms - 165) / 5);
            cut(g, x - 3, base - 15, 6, 11, INK);
            cut(g, x - 5, base - 21, 10, 10, INK);
            cut(g, x - 4, base - 20, 8, 8, RUST);
            rect(g, x - 2, base - 19, 3, 2, EDGE);
            cut(g, x - 10, base - 7, 20, 8, INK);
            rect(g, x - 9, base - 5, 18, 3, 0xffdb9443);
            rect(g, x - 8, base - 5, 5, 1, LIGHT);
        }
        g.pose().popMatrix();
    }


    private void renderNotice(GuiGraphicsExtractor g) {

        if (noticeKey == null) return;
        long elapsed = System.currentTimeMillis() - noticeStarted;
        if (elapsed > 2200) {
            noticeKey = null;
            return;
        }
        int widthBox = catalogOpen ? catalogW - 64 : create ? modalW - 64 : pw - 16;
        int x = (width - widthBox) / 2;
        var lines = font.split(tr(noticeKey), widthBox - 18);
        int heightBox = Math.max(23, lines.size() * 10 + 6);
        int y = Math.max(0, (catalogOpen ? catalogY : create ? modalY : top) + 28 - heightBox);
        g.pose().pushMatrix();
        g.nextStratum();
        g.fill(x, y, x + widthBox, y + heightBox, isSuccessNotice(noticeKey) ? GREEN : WINE);
        g.outline(x + 2, y + 2, widthBox - 4, heightBox - 4, EDGE);
        for (int i = 0; i < lines.size(); i++) {
            var line = lines.get(i);
            g.text(font, line, (width - font.width(line)) / 2, y + (heightBox - lines.size() * 10) / 2 + i * 10 + 1, LIGHT, false);
        }
        g.pose().popMatrix();
        renderStampEffect(g);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {

        // La Red Games' original loop has five frames at 80 ms each.
        coinFrame = (int) (net.minecraft.util.Util.getMillis() / 80 % 5);
        pointerX = mx;
        pointerY = my;
        if (catalogOpen) renderCatalog(g, mx, my);
        else if (create) renderCreate(g, mx, my);
        else if (System.currentTimeMillis() - turnStarted < TURN_MS) renderMain(g, -1, -1);
        else renderMain(g, mx, my);
        for (EditBox box : List.of(search, catalogSearch, offerCount, wantCount, duration, bidCount)) {
            if (!box.visible) continue;
            int x = box.getX() - 4, y = box.getY() - 5, w = box.getWidth() + 8;
            if (box.isFocused()) {
                rect(g, x, y, w, 18, GREEN);
                rect(g, x + 1, y + 1, w - 2, 16, INK);
                box.extractRenderState(g, mx, my, delta);
            } else {
                inset(g, x, y, w, 18, false);
                boolean empty = box.getValue().isEmpty();
                String value = empty ? box.getMessage().getString() : box.getValue();
                g.text(font, font.plainSubstrByWidth(value, box.getWidth()), box.getX(), box.getY(), empty ? BROWN : INK, false);
            }
        }
        long elapsed = System.currentTimeMillis() - turnStarted;
        if (!create && elapsed < TURN_MS) turnPage(g, elapsed);
        else previousPage = List.of();
        renderNotice(g);
    }

    private int available(ItemStack template) {
        int found = 0;
        if (minecraft != null && minecraft.player != null) {
            for (int index = 0; index < minecraft.player.getInventory().getContainerSize(); index++) {
                ItemStack candidate = minecraft.player.getInventory().getItem(index);
                if (com.pyding.trade_hub.data.StackIO.same(candidate, template)) {
                    found += candidate.getCount();
                }
            }
        }
        return found;
    }

    private void openCatalog() {
        if (catalog.isEmpty()) {
            BuiltInRegistries.ITEM.forEach(item -> {
                ItemStack stack = new ItemStack(item);
                if (!stack.isEmpty()) {
                    catalog.add(stack);
                }
            });
            catalog.sort(Comparator.comparing(stack -> stack.getHoverName().getString().toLowerCase(Locale.ROOT)));
        }
        catalogOpen = true;
        catalogScroll = 0;
        lastCatalogQuery = "\u0000";
        catalogSearch.setValue("");
        updateVisibility();
    }

    private void closeCatalog() {
        catalogOpen = false;
        setFocused(null);
        updateVisibility();
    }

    private void closeCreate() {
        create = false;
        catalogOpen = false;
        slot = -1;
        setFocused(null);
        updateVisibility();
    }

    @Override
    protected boolean scrollCatalog(double amount) {
        if (System.currentTimeMillis() - turnStarted < TURN_MS) return true;
        if (catalogOpen) {
            filterCatalog();
            catalogScroll = Math.max(0, Math.min(maxCatalogScroll(), catalogScroll - (int) Math.signum(amount)));
            return true;
        }
        return false;
    }

    private boolean catalogClick(double mx, double my) {
        if (hit(mx, my, catalogCloseButtonArea())) {
            playClick();
            closeCatalog();
            return true;
        }
        int startX = catalogX + 16;
        int startY = catalogY + 61;
        if (hit(mx, my, catalogUpButtonArea())) {
            playClick();
            catalogScroll = Math.max(0, catalogScroll - 1);
            return true;
        }
        if (hit(mx, my, catalogDownButtonArea())) {
            playClick();
            catalogScroll = Math.min(maxCatalogScroll(), catalogScroll + 1);
            return true;
        }
        filterCatalog();
        for (int i = 0; i < CATALOG_COLUMNS * CATALOG_ROWS; i++) {
            int actual = catalogScroll * CATALOG_COLUMNS + i;
            if (actual >= catalogResults.size()) break;
            int x = startX + (i % CATALOG_COLUMNS) * CATALOG_CELL;
            int y = startY + (i / CATALOG_COLUMNS) * CATALOG_CELL;
            if (hit(mx, my, x, y, 20, 20)) {
                playClick();
                ItemStack selectedItem = catalogResults.get(actual);
                Identifier id = BuiltInRegistries.ITEM.getKey(selectedItem.getItem());
                wantedId = id.toString();
                closeCatalog();
                return true;
            }
        }
        return true;
    }

    private boolean createClick(double mx, double my) {
        if (hit(mx, my, createCloseButtonArea())) {
            playClick();
            closeCreate();
            return true;
        }
        if (hit(mx, my, wantedArea())) {
            playClick();
            openCatalog();
            return true;
        }
        if (hit(mx, my, createModeButtonArea())) {
            playClick();
            auction = !auction;
            updateVisibility();
            return true;
        }
        int invX = modalX + 67;
        int invY = modalY + 121;
        for (int row = 0; row < 4; row++) {
            for (int col = 0; col < 9; col++) {
                if (hit(mx, my, invX + col * 19, invY + row * 19, 18, 18)) {
                    int next = row == 3 ? col : 9 + row * 9 + col;
                    if (minecraft != null && minecraft.player != null && !minecraft.player.getInventory().getItem(next).isEmpty()) {
                        playClick();
                        slot = next;
                    }
                    return true;
                }
            }
        }
        if (hit(mx, my, publishButtonArea())) {
            playClick();
            if (slot < 0) {
                showNotice("message.trade_hub.select_offer");
            } else if (number(offerCount.getValue(), 0) <= 0 || number(wantCount.getValue(), 0) <= 0) {
                showNotice("message.trade_hub.invalid_amount");
            } else if (wantedId.isBlank()) {
                showNotice("message.trade_hub.invalid_item");
            } else if (auction && number(duration.getValue(), 0) <= 0) {
                showNotice("message.trade_hub.invalid_duration");
            } else {
                rememberStampClick("message.trade_hub.created", mx, my);
                action("create", new UUID(0, 0), number(offerCount.getValue(), 0));
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        int button = event.button();
        if (System.currentTimeMillis() - turnStarted < TURN_MS) return true;
        if (button != 0) return super.mouseClicked(event, doubleClick);
        for (EditBox box : List.of(search, catalogSearch, offerCount, wantCount, duration, bidCount)) {
            if (box.visible && hit(mx, my, box.getX() - 4, box.getY() - 5, box.getWidth() + 8, 18)) {
                return super.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(Math.max(box.getX(), Math.min(mx, box.getX() + box.getWidth() - 1)), box.getY() + 4, event.buttonInfo()), doubleClick);
            }
        }
        if (catalogOpen) {
            return catalogClick(mx, my);
        }
        if (create) {
            if (createClick(mx, my)) return true;
            return super.mouseClicked(event, doubleClick);
        }
        if (hit(mx, my, createButtonArea())) {
            playClick();
            create = true;
            selected = null;
            setFocused(null);
            updateVisibility();
            return true;
        }
        if (hit(mx, my, claimButtonArea())) {
            playClick();
            action("claim", new UUID(0, 0), 0);
            return true;
        }
        if (hit(mx, my, tabArea(false)) || hit(mx, my, tabArea(true))) {
            boolean personal = hit(mx, my, tabArea(true));
            if (mine == personal) return true;
            startTurn(personal);
            mine = personal;
            noticeKey = null;
            filter = "all";
            itemScope = "all";
            search.setValue("");
            page = 0;
            updateVisibility();
            return true;
        }
        boolean changeScope = hit(mx, my, scopeButtonArea());
        if (changeScope || hit(mx, my, filterButtonArea())) {
            playClick();
            if (changeScope) {
                itemScope = switch (itemScope) {
                    case "all" -> "offered";
                    case "offered" -> "wanted";
                    default -> "all";
                };
            } else {
                filter = filter.equals("all") ? "trade" : filter.equals("trade") ? "auction" : "all";
            }
            page = 0;
            selected = null;
            updateVisibility();
            return true;
        }
        if (hit(mx, my, previousButtonArea())) {
            changePage(-1);
            return true;
        }
        if (hit(mx, my, nextButtonArea())) {
            changePage(1);
            return true;
        }
        TradeRecord chosen = selectedAuction();
        if (chosen != null && !mine) {
            if (hit(mx, my, bidButtonArea())) {
                playClick();
                rememberStampClick("message.trade_hub.bid_placed", mx, my);
                action("bid", chosen.id, number(bidCount.getValue(), 0));
                return true;
            }
        }
        List<TradeRecord> list = currentPage();
        for (int index = 0; index < list.size(); index++) {
            ClickArea card = cardArea(index);
            TradeRecord record = list.get(index);
            if (mine && hit(mx, my, toggleButtonArea(card))) {
                playClick();
                action("toggle", record.id, 0);
                return true;
            }
            if (mine && hit(mx, my, deleteButtonArea(card))) {
                playClick();
                action("delete", record.id, 0);
                return true;
            }
            if (hit(mx, my, card)) {
                playClick();
                if (!mine && !record.auction) {
                    rememberStampClick("message.trade_hub.traded", mx, my);
                    action("buy", record.id, 0);
                } else if (!mine && remaining(record) > 0) {
                    selected = record.id;
                    bidCount.setValue(String.valueOf(Math.max(record.wantedCount, record.highestBid + 1)));
                    updateVisibility();
                }
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        int key = event.key();
        if (!create && !(getFocused() instanceof EditBox)
            && (key == InputConstants.KEY_LEFT || key == InputConstants.KEY_RIGHT)) {
            if (System.currentTimeMillis() - turnStarted >= TURN_MS) {
                changePage(key == InputConstants.KEY_LEFT ? -1 : 1);
            }
            return true;
        }
        if (minecraft != null && minecraft.options.keyInventory.matches(event)) {
            if (getFocused() instanceof EditBox activeField && activeField.isFocused() && activeField.visible) {
                return super.keyPressed(event);
            }
            onClose();
            return true;
        }
        if (key == 256 && catalogOpen) {
            playClick();
            closeCatalog();
            return true;
        }
        if (key == 256 && create) {
            playClick();
            closeCreate();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void removed() {
        super.removed();
        if (minecraft.getConnection() != null) action("close", new UUID(0, 0), 0);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
