package mindustry.ui.dialogs;

import arc.*;
import arc.graphics.*;
import arc.scene.ui.*;
import arc.scene.ui.layout.*;
import arc.util.*;
import mindustry.content.*;
import mindustry.game.*;
import mindustry.game.TestMap.*;
import mindustry.gen.*;
import mindustry.graphics.*;
import mindustry.type.*;
import mindustry.ui.*;

import static mindustry.Vars.*;

/** Summons waves and units on the test map. */
public class TestMapDialog extends BaseDialog{
    private WaveKind kind = WaveKind.standard;
    private int wave = 10, amount = 5;
    private UnitType unit = UnitTypes.dagger;
    private boolean ally, atCamera;

    public TestMapDialog(){
        super("@testmap.panel");
        TestMap.init();

        shouldPause = true;
        addCloseButton();
        buttons.button("@testmap.clear", Icon.trash, () -> {
            TestMap.clearEnemies();
            hide();
        });

        shown(this::rebuild);
        onResize(this::rebuild);
    }

    private void rebuild(){
        cont.clear();

        float width = Math.min(Core.graphics.getWidth() / Scl.scl(1f) - 40f, 760f);

        cont.pane(t -> {
            t.top().margin(10f);
            t.defaults().width(width).left();

            header(t, "@testmap.waves");

            t.table(kinds -> {
                kinds.left();
                ButtonGroup<TextButton> group = new ButtonGroup<>();
                int cols = width < 600f ? 2 : 3, i = 0;
                for(WaveKind k : WaveKind.values()){
                    kinds.button("@testmap.wave." + k.name(), Styles.flatTogglet, () -> kind = k).group(group).checked(kind == k).height(46f).growX().uniformX().pad(2f);
                    if(++i % cols == 0) kinds.row();
                }
            }).row();

            slider(t, "@testmap.wavenumber", 1, 150, wave, value -> wave = value);

            t.button("@testmap.callwave", Icon.play, Styles.flatt, () -> {
                TestMap.summonWave(kind, wave);
                hide();
            }).height(54f).padTop(4f).row();

            t.check("@testmap.timer", state.rules.waveTimer, b -> {
                state.rules.waveTimer = b;
                state.wavetime = state.rules.waveSpacing;
            }).get().left();
            t.row();

            header(t, "@testmap.units");

            t.table(options -> {
                options.defaults().height(46f).growX().uniformX().pad(2f);

                ButtonGroup<TextButton> teams = new ButtonGroup<>();
                options.button("@testmap.enemies", Styles.flatTogglet, () -> ally = false).group(teams).checked(!ally);
                options.button("@testmap.allies", Styles.flatTogglet, () -> ally = true).group(teams).checked(ally);
                options.row();

                ButtonGroup<TextButton> places = new ButtonGroup<>();
                options.button("@testmap.atspawn", Styles.flatTogglet, () -> atCamera = false).group(places).checked(!atCamera);
                options.button("@testmap.atcamera", Styles.flatTogglet, () -> atCamera = true).group(places).checked(atCamera);
            }).row();

            slider(t, "@testmap.amount", 1, 50, amount, value -> amount = value);

            t.table(Tex.button, units -> {
                units.left();
                int cols = Math.max((int)((width - 30f) / 54f), 1), i = 0;
                ButtonGroup<ImageButton> group = new ButtonGroup<>();
                for(UnitType type : content.units()){
                    if(type.isHidden() || type.internal) continue;

                    units.button(new arc.scene.style.TextureRegionDrawable(type.uiIcon), Styles.clearNoneTogglei, iconMed, () -> unit = type)
                        .size(50f).pad(2f).group(group).checked(unit == type).tooltip(type.localizedName).get().getImage().setScaling(Scaling.fit);
                    if(++i % cols == 0) units.row();
                }
            }).row();

            t.button("", Icon.units, Styles.flatt, () -> {
                Team team = ally ? state.rules.defaultTeam : state.rules.waveTeam;
                var spawn = spawner.getSpawns().find(s -> s.floor().isLiquid == unit.naval);
                float x = Core.camera.position.x, y = Core.camera.position.y;
                if(!atCamera && spawn != null){
                    x = spawn.worldx();
                    y = spawn.worldy();
                }

                boolean spawned = TestMap.summonUnits(unit, team, amount, x, y);
                hide();
                if(!spawned) ui.showInfoToast("@testmap.noplace", 4f);
            }).update(b -> b.setText(Core.bundle.format("testmap.callunits", unit.localizedName, amount))).height(54f).padTop(4f).row();

            header(t, "@testmap.options");

            var rules = state.rules.teams.get(state.rules.defaultTeam);
            t.check("@testmap.cheat", rules.cheat, b -> rules.cheat = b).get().left();
            t.row();
            t.check("@testmap.instant", state.rules.instantBuild, b -> state.rules.instantBuild = b).get().left();
        }).growY().scrollX(false);
    }

    private void header(Table t, String text){
        t.add(text).color(Pal.accent).padTop(12f).row();
        t.image(Tex.whiteui, Pal.accent).height(3f).padBottom(6f).row();
    }

    private void slider(Table t, String text, int min, int max, int value, arc.func.Intc cons){
        Label label = new Label(value + "", Styles.outlineLabel);
        Slider slider = new Slider(min, max, 1, false);
        slider.setValue(value);
        slider.moved(v -> {
            cons.get((int)v);
            label.setText((int)v + "");
        });

        Table over = new Table();
        over.margin(4f, 14f, 4f, 14f).touchable = arc.scene.event.Touchable.disabled;
        over.add(text, Styles.outlineLabel).color(Color.white).left().growX();
        over.add(label).right();
        t.stack(slider, over).height(44f).padTop(4f).row();
    }
}
