package mindustry.ui.fragments;

import arc.*;
import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.*;
import arc.scene.*;
import arc.scene.actions.*;
import arc.scene.event.*;
import arc.scene.style.*;
import arc.scene.ui.*;
import arc.scene.ui.ImageButton.*;
import arc.scene.ui.TextButton.*;
import arc.scene.ui.layout.*;
import arc.struct.*;
import arc.util.*;
import mindustry.core.*;
import mindustry.core.GameState.*;
import mindustry.game.*;
import mindustry.game.EventType.*;
import mindustry.game.Saves.*;
import mindustry.gen.*;
import mindustry.graphics.*;
import mindustry.ui.*;

import static mindustry.Vars.*;
import static mindustry.gen.Tex.*;

public class MenuFragment{
    private static final float logoWidth = 330f, logoTop = 50f, menuWidth = 330f, menuHeight = 58f, submenuWidth = 380f, slabPad = 38f;

    private Table container, submenu;
    private Button currentMenu;
    private float submenuOpen, submenuTarget;
    private MenuRenderer renderer;
    private Seq<MenuButton> customButtons = new Seq<>();
    public Seq<MenuButton> desktopButtons = null;

    public void build(Group parent){
        renderer = new MenuRenderer();

        Group group = new WidgetGroup();
        group.setFillParent(true);
        group.visible(() -> !ui.editor.isShown());
        parent.addChild(group);

        parent = group;

        parent.fill((x, y, w, h) -> {
            renderer.render();
            if(!mobile) drawPanels();
        });

        parent.fill(c -> {
            c.pane(Styles.noBarPane, cont -> {
                container = cont;
                cont.name = "menu container";

                if(!mobile){
                    c.left();
                    buildDesktop();
                    Events.on(ResizeEvent.class, event -> buildDesktop());
                    //the last save may have changed
                    Events.on(ClientLoadEvent.class, event -> Core.app.post(this::buildDesktop));
                    Events.on(StateChangeEvent.class, event -> {
                        if(event.to == State.menu) Core.app.post(this::buildDesktop);
                    });
                }else{
                    buildMobile();
                    Events.on(ResizeEvent.class, event -> buildMobile());
                }
            }).with(pane -> {
                pane.setOverscroll(false, false);
            }).grow();
            c.visible(this::showMenu);
        });

        parent.fill(c -> c.bottom().right().button(Icon.discord, new ImageButtonStyle(){{
            up = discordBanner;
        }}, ui.discord::show).visible(() -> !ui.consolefrag.shown()).marginTop(9f).marginLeft(10f).tooltip("@discord").size(84, 45).name("discord"));

        //info icon
        if(mobile){
            //left/right gutter areas
            parent.fill((x, y, w, h) -> {
                x = 0f;
                y = 0f;
                w = Core.graphics.getWidth();
                h = Core.graphics.getHeight();
                if(Core.scene.marginLeft > 0){
                    paneRight.draw(x, y, Core.scene.marginLeft, h);
                }

                if(Core.scene.marginRight > 0){
                    paneLeft.draw(x + w - Core.scene.marginRight, y, Core.scene.marginRight, h);
                }

                if(Core.scene.marginBottom > 0){
                    Tex.paneTop.draw(Core.scene.marginLeft, 0, Core.graphics.getWidth() - Core.scene.marginRight - Core.scene.marginLeft, Core.scene.marginBottom);
                }
            });

            parent.fill(c -> {
                c.bottom().left();
                c.button(Icon.terminal, () -> ui.consolefrag.toggleMobile()).visible(() -> !ui.consolefrag.shown() && Core.settings.getBool("console")).pad(4f).size(60f).left().row();

                c.button("", new TextButtonStyle(){{
                    font = Fonts.def;
                    fontColor = Color.white;
                    up = infoBanner;
                }}, ui.about::show).size(84, 45).visible(() -> !ui.consolefrag.shown()).name("info");
            });
        }else if(becontrol.active()){
            parent.fill(c -> c.bottom().right().button("@be.check", Icon.refresh, () -> {
                ui.loadfrag.show();
                becontrol.checkUpdate(result -> {
                    ui.loadfrag.hide();
                    if(!result){
                        ui.showInfo("@be.noupdates");
                    }
                });
            }).size(200, 60).name("becheck").update(t -> {
                t.getLabel().setColor(becontrol.isUpdateAvailable() ? Tmp.c1.set(Color.white).lerp(Pal.accent, Mathf.absin(5f, 1f)) : Color.white);
            }));
        }

        String versionText = ((Version.build == -1) ? "[#fc8140aa]" : "[#ffffffba]") + Version.combined();
        parent.fill((x, y, w, h) -> {
            if(!showMenu()) return;

            TextureRegion logo = Core.atlas.find("logo");
            float width = Core.graphics.getWidth(), height = Core.graphics.getHeight() - Core.scene.marginTop;
            float logoscl = Scl.scl(1) * logo.scale;
            float logow = Math.min(logo.width * logoscl, Core.graphics.getWidth() - Scl.scl(20));
            float logoh = logow * (float)logo.height / logo.width;

            if(!mobile){
                //the logo is part of the menu column
                logow = Math.min(Scl.scl(logoWidth), width - Scl.scl(20));
                logoh = logow * (float)logo.height / logo.width;
                float lx = Core.scene.marginLeft + menuPad() + Scl.scl(menuWidth) / 2f, ly = height - Scl.scl(logoTop) - logoh / 2f - (Core.settings.getBool("macnotch") ? Scl.scl(macNotchHeight) : 0f);

                Draw.color();
                Draw.rect(logo, (int)lx, (int)ly, logow, logoh);

                Fonts.outline.setColor(Color.white);
                Fonts.outline.draw(versionText, lx, ly - logoh / 2f - Scl.scl(8f), Align.center);
                return;
            }

            float fx = (int)(width / 2f);
            float fy = (int)(height - 6 - logoh) + logoh / 2 - (Core.graphics.isPortrait() ? Scl.scl(30f) : 0f);
            if(Core.settings.getBool("macnotch") ){
                fy -= Scl.scl(macNotchHeight);
            }

            Draw.color();
            Draw.rect(logo, fx, fy, logow, logoh);

            Fonts.outline.setColor(Color.white);
            Fonts.outline.draw(versionText, fx, fy - logoh/2f - Scl.scl(2f), Align.center);
        }).touchable = Touchable.disabled;
    }

    /** The menu is hidden behind dialogs that cover the entire screen, as it would only be a distraction there. */
    private boolean showMenu(){
        for(Element e : Core.scene.root.getChildren()){
            if(e instanceof Dialog && e.fillParent && e.visible) return false;
        }
        return true;
    }

    private void buildMobile(){
        container.clear();
        container.name = "buttons";
        container.setSize(Core.graphics.getWidth(), Core.graphics.getHeight());

        float size = 120f;
        container.defaults().size(size).pad(5).padTop(4f);

        MobileButton
            play = new MobileButton(Icon.play, "@campaign", () -> checkPlay(ui.planet::show)),
            custom = new MobileButton(Icon.rightOpenOut, "@customgame", () -> checkPlay(ui.custom::show)),
            maps = new MobileButton(Icon.download, "@loadgame", () -> checkPlay(ui.load::show)),
            join = new MobileButton(Icon.add, "@joingame", () -> checkPlay(ui.join::show)),
            editor = new MobileButton(Icon.terrain, "@editor", () -> checkPlay(ui.maps::show)),
            test = new MobileButton(Icon.wrench, "@testmap", () -> checkPlay(() -> ui.loadAnd(TestMap::load))),
            tools = new MobileButton(Icon.settings, "@settings", ui.settings::show),
            mods = new MobileButton(Icon.book, "@mods", ui.mods::show),
            exit = new MobileButton(Icon.exit, "@quit", () -> Core.app.exit()),
            about = new MobileButton(Icon.info, "@about.button", ui.about::show);

        Seq<MobileButton> customs = customButtons.map(b -> new MobileButton(b.icon, b.text, b.runnable == null ? () -> {} : b.runnable));

        if(!Core.graphics.isPortrait()){
            container.marginTop(60f);
            container.add(play);
            container.add(join);
            container.add(custom);
            container.add(maps);
            // add odd custom buttons
            for(int i = 1; i < customs.size; i += 2){
                container.add(customs.get(i));
            }
            container.row();

            container.add(editor);
            container.add(test);
            container.add(tools);
            container.add(mods);
            // add even custom buttons (before the exit button)
            for(int i = 0; i < customs.size; i += 2){
                container.add(customs.get(i));
            }
            container.add(ios ? about : exit);
        }else{
            container.marginTop(0f);
            container.add(play);
            container.add(maps);
            container.row();
            container.add(custom);
            container.add(join);
            container.row();
            container.add(editor);
            container.add(tools);
            container.row();
            container.add(mods);
            container.add(test);
            container.row();
            // add custom buttons
            for(int i = 0; i < customs.size; i++){
                container.add(customs.get(i));
                if(i % 2 == 1) container.row();
            }
            container.add(ios ? about : exit);
        }
    }

    private void buildDesktop(){
        container.clear();
        container.setSize(Core.graphics.getWidth(), Core.graphics.getHeight());

        currentMenu = null;
        container.left();
        container.add().width(menuPad() / Scl.scl(1f));
        container.table(t -> {
            //leave space for the logo
            float top = logoTop + logoWidth / 7f + 50f;
            t.marginTop(top).marginBottom(20f);
            t.left();
            t.defaults().width(menuWidth).padBottom(2f);
            t.name = "buttons";

            boolean hasContinue = continueButton(t);

            if(desktopButtons == null){
                desktopButtons = Seq.with(
                    new MenuButton("@play", Icon.play,
                        new MenuButton("@campaign", Icon.play, () -> checkPlay(ui.planet::show)).describe("@menu.campaign.description"),
                        new MenuButton("@joingame", Icon.add, () -> checkPlay(ui.join::show)).describe("@menu.joingame.description"),
                        new MenuButton("@customgame", Icon.terrain, () -> checkPlay(ui.custom::show)).describe("@menu.customgame.description"),
                        new MenuButton("@loadgame", Icon.download, () -> checkPlay(ui.load::show)).describe("@menu.loadgame.description")
                    ),
                    new MenuButton("@database.button", Icon.menu,
                        new MenuButton("@schematics", Icon.paste, ui.schematics::show).describe("@menu.schematics.description"),
                        new MenuButton("@database", Icon.book, ui.database::show).describe("@menu.database.description"),
                        new MenuButton("@about.button", Icon.info, ui.about::show).describe("@menu.about.description")
                    ),
                    new MenuButton("@testmap", Icon.wrench, () -> checkPlay(() -> ui.loadAnd(TestMap::load))),
                    new MenuButton("@editor", Icon.terrain, () -> checkPlay(ui.maps::show)), steam ? new MenuButton("@workshop", Icon.steam, platform::openWorkshop) : null,
                    new MenuButton("@mods", Icon.book, ui.mods::show),
                    new MenuButton("@settings", Icon.settings, ui.settings::show)
                );
            }

            //use smaller buttons if there is not enough space
            float space = (Core.graphics.getHeight() - Core.scene.marginTop - Core.scene.marginBottom) / Scl.scl(1f) - top - 20f - (hasContinue ? 80f : 0f);
            int count = desktopButtons.count(b -> b != null) + customButtons.size + 1;
            t.defaults().height(Mathf.clamp(space / count - 4f, 42f, menuHeight));

            buttons(t, desktopButtons.toArray(MenuButton.class));
            buttons(t, customButtons.toArray(MenuButton.class));
            buttons(t, new MenuButton("@quit", Icon.exit, Core.app::exit));
        }).width(menuWidth).growY();

        container.table(t -> {
            submenu = t;
            t.name = "submenu";
            t.color.a = submenuOpen = 0f;
            submenuTarget = 0f;
            t.top().left();
            t.visible(() -> !t.getChildren().isEmpty());
            t.update(() -> {
                submenuOpen = Mathf.lerp(submenuOpen, submenuTarget, 1f - (float)Math.exp(-Math.min(Core.graphics.getDeltaTime(), 0.05f) * 16f));
                t.color.a = Mathf.clamp(submenuOpen * 1.6f - 0.6f);
                t.setTranslation((submenuOpen - 1f) * Scl.scl(70f), 0f);
                if(submenuTarget <= 0f && submenuOpen < 0.03f) t.clearChildren();
            });
        }).width(submenuWidth).padLeft(slabPad * 2f).growY();
    }

    /** @return the space on the left of the menu, in pixels. */
    private float menuPad(){
        return Scl.scl(slabPad);
    }

    /** Draws the panels behind the menu and the submenu. They reach over the entire height of the screen. */
    private void drawPanels(){
        if(!showMenu()) return;

        float h = Core.graphics.getHeight(), left = Core.scene.marginLeft, line = Scl.scl(2f);
        float x1 = left + menuPad() + Scl.scl(menuWidth + slabPad), x2 = x1 + Scl.scl(submenuWidth + slabPad * 2f) * submenuOpen;

        if(submenuOpen > 0.01f && !submenu.getChildren().isEmpty()){
            Draw.color(0.075f, 0.065f, 0.045f, 0.9f);
            Fill.crect(x1, 0f, x2 - x1, h);
            Draw.color(Pal.accent, 0.55f);
            Fill.crect(x2 - line, 0f, line, h);
            shade(x2, h, 0.45f);
            shade(x1, h, 0.5f * submenuOpen);
        }else{
            shade(x1, h, 0.45f);
        }

        Draw.color(0.035f, 0.031f, 0.024f, 0.94f);
        Fill.crect(0f, 0f, x1, h);
        Draw.color(Pal.accent, 0.3f);
        Fill.crect(x1 - line, 0f, line, h);
        Draw.color();
    }

    /** Draws a shadow on the right of a panel. */
    private void shade(float x, float h, float alpha){
        float c1 = Color.toFloatBits(0f, 0f, 0f, alpha), c2 = Color.toFloatBits(0f, 0f, 0f, 0f), w = Scl.scl(26f);
        Draw.color();
        Fill.quad(x, 0f, c1, x, h, c1, x + w, h, c2, x + w, 0f, c2);
    }

    /** Adds a button that loads the most recent save, if there is one. @return whether the button was added */
    private boolean continueButton(Table t){
        SaveSlot last = null;
        for(SaveSlot slot : control.saves.getSaveSlots()){
            if(slot.meta == null || slot.meta.rules == null) continue;
            //sectors are only playable through the save that belongs to them
            if(slot.isSector() && slot.getSector().save != slot) continue;
            if(last == null || slot.getTimestamp() > last.getTimestamp()) last = slot;
        }
        if(last == null) return false;

        SaveSlot slot = last;
        String name = slot.isSector() ? slot.getSector().name() : slot.getName();

        Button button = t.button(b -> {
            b.left().marginLeft(16f).marginRight(12f);
            b.image(Icon.play).color(Pal.accent).scaling(Scaling.none).size(32f).padRight(14f);
            b.table(info -> {
                info.left().defaults().left();
                info.add("@continue").color(Pal.accent).row();
                info.add(name + (slot.meta.wave > 1 ? "[gray] / []" + Core.bundle.format("save.wave", slot.meta.wave) : "")).color(Color.valueOf("a3977d")).ellipsis(true).growX();
            }).growX();
        }, Styles.defaultb, () -> checkPlay(() -> {
            if(slot.isSector()){
                control.playSector(slot.getSector());
            }else{
                ui.load.runLoadSave(slot);
            }
        })).height(66f).padBottom(14f).get();
        button.name = "continue";
        t.row();
        return true;
    }

    private void checkPlay(Runnable run){
        if(!mods.hasContentErrors()){
            run.run();
        }else{
            ui.showInfo("@mod.noerrorplay");
        }
    }

    private void closeSubmenu(){
        if(submenuTarget > 0f) UISounds.playSlide(false);
        currentMenu = null;
        submenuTarget = 0f;
    }

    private void openSubmenu(Button button, MenuButton menu){
        currentMenu = button;
        UISounds.playSlide(true);
        submenuTarget = 1f;
        //the panel stays open when switching between submenus, only the content moves in again
        submenuOpen = Math.min(submenuOpen, 0.72f);
        submenu.clearChildren();

        //the first entry is on the same height as the first button of the menu
        Element first = button.parent.getChildren().first();
        float header = 52f, space = (submenu.getHeight() - first.getY(Align.topLeft)) / Scl.scl(1f) - header;
        submenu.add().height(Math.max(space, 0f)).row();
        submenu.table(t -> {
            t.left();
            t.add(menu.text).color(Pal.accent).fontScale(1.15f).left().padLeft(16f).row();
            t.image(Tex.whiteui, Pal.accent).color(Color.valueOf("5a4a2c")).height(2f).growX().padTop(8f);
        }).height(header - 10f).padBottom(10f).growX().row();

        for(MenuButton b : menu.submenu){
            if(b == null) continue;
            Button out = submenu.button(c -> {
                c.left().marginLeft(16f).marginRight(12f);
                c.image(b.icon == null ? Styles.none : b.icon).scaling(Scaling.none).size(32f).padRight(16f);
                c.table(info -> {
                    info.left().defaults().left().growX();
                    ink(info.add(b.text).get(), Color.white);
                    if(b.description != null){
                        info.row();
                        Label label = info.add(b.description).wrap().padTop(1f).get();
                        ink(label, Color.valueOf("a3977d"));
                    }
                }).growX();
            }, Styles.menub, () -> {
                closeSubmenu();
                b.runnable.run();
            }).growX().height(b.description == null ? menuHeight : 74f).padBottom(2f).get();
            Glide.inkIcons(out);
            submenu.row();
        }
    }

    /** Makes a label inside a button readable on top of the highlight. */
    private static void ink(Label label, Color base){
        label.update(() -> {
            Element e = label;
            while(e != null && !(e instanceof Button)) e = e.parent;
            boolean over = e instanceof Button b && (b.isOver() || b.isPressed());
            label.setColor(Tmp.c1.set(label.color).lerp(over ? Glide.ink : base, Math.min(Core.graphics.getDeltaTime() * 22f, 1f)));
        });
        label.setColor(base);
    }

    private void buttons(Table t, MenuButton... buttons){
        for(MenuButton b : buttons){
            if(b == null) continue;
            Button[] out = {null};
            out[0] = t.button(b.text, b.icon, Styles.menut, () -> {
                if(currentMenu == out[0]){
                    closeSubmenu();
                }else if(b.submenu != null && b.submenu.any()){
                    openSubmenu(out[0], b);
                }else{
                    closeSubmenu();
                    b.runnable.run();
                }
            }).marginLeft(16f).get();
            if(out[0] instanceof TextButton text){
                text.getLabel().setAlignment(Align.left);
                text.getLabelCell().padLeft(14f);
                //icons have different sizes, make sure that the text is still aligned
                for(var cell : text.getCells()){
                    if(cell.get() instanceof Image image){
                        image.setScaling(Scaling.none);
                        cell.size(32f);
                    }
                }
            }
            Glide.inkIcons(out[0]);
            out[0].update(() -> out[0].setChecked(currentMenu == out[0]));
            t.row();
        }
    }

    /** Adds a custom button to the menu. */
    public void addButton(String text, Drawable icon, Runnable callback){
        addButton(new MenuButton(text, icon, callback));
    }

    /** Adds a custom button to the menu. */
    public void addButton(String text, Runnable callback){
        addButton(text, Styles.none, callback);
    }

    /**
     * Adds a custom button to the menu.
     * If {@link MenuButton#submenu} is null or the player is on mobile, {@link MenuButton#runnable} is invoked on click.
     * Otherwise, {@link MenuButton#submenu} is shown.
     */
    public void addButton(MenuButton button){
        customButtons.add(button);
    }

    /** Represents a menu button definition. */
    public static class MenuButton{
        public final Drawable icon;
        public final String text;
        /** Runnable ran when the button is clicked. Ignored on desktop if {@link #submenu} is not null. */
        public final Runnable runnable;
        /** Submenu shown when this button is clicked. Used instead of {@link #runnable} on desktop. */
        public final @Nullable Seq<MenuButton> submenu;
        /** Text shown below the name in a submenu. */
        public @Nullable String description;

        /** Sets the text that is shown below the name in a submenu. */
        public MenuButton describe(String description){
            this.description = description;
            return this;
        }

        /** Constructs a simple menu button, which behaves the same way on desktop and mobile. */
        public MenuButton(String text, Drawable icon, Runnable runnable){
            this.icon = icon;
            this.text = text;
            this.runnable = runnable;
            this.submenu = null;
        }

        /** Constructs a button that runs the runnable when clicked on mobile or shows the submenu on desktop. */
        public MenuButton(String text, Drawable icon, Runnable runnable, MenuButton... submenu){
            this.icon = icon;
            this.text = text;
            this.runnable = runnable;
            this.submenu = submenu != null ? Seq.with(submenu) : null;
        }

        /** Comstructs a desktop-only button; used internally. */
        MenuButton(String text, Drawable icon, MenuButton... submenu){
            this.icon = icon;
            this.text = text;
            this.runnable = () -> {};
            this.submenu = submenu != null ? Seq.with(submenu) : null;
        }
    }
}
