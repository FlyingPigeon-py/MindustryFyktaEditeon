package mindustry.ui;

import arc.*;
import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.graphics.g2d.TextureAtlas.*;
import arc.scene.style.*;
import arc.scene.ui.Button.*;
import arc.scene.ui.CheckBox.*;
import arc.scene.ui.Dialog.*;
import arc.scene.ui.ImageButton.*;
import arc.scene.ui.Label.*;
import arc.scene.ui.ScrollPane.*;
import arc.scene.ui.Slider.*;
import arc.scene.ui.TextButton.*;
import arc.scene.ui.TextField.*;
import arc.scene.ui.TreeElement.*;
import arc.scene.ui.layout.*;
import mindustry.annotations.Annotations.*;
import mindustry.gen.*;
import mindustry.graphics.*;

import static mindustry.gen.Tex.*;

@StyleDefaults
public class Styles{
    //TODO all these names are inconsistent and not descriptive
    public static Drawable black, black9, black8, black6, black3, black5, grayPanel, grayPanelDark, none, flatDown, flatOver, accentDrawable,
    /** Horizontal line that fades out to both sides. */
    fadeLine,
    /** Background of the selected entry in a menu. */
    menuDown,
    /** Background of dialogs. Draws a panel around the ones that do not cover the entire screen. */
    dialogPanel,
    /** Background of tooltips. */
    tooltip,
    /** Backgrounds with a highlight that moves between buttons, see {@link Glide}. */
    glideFlat, glideButton, glideButtonUp, glideMenu, glideMenuUp, glideMenuDown;

    public static ButtonStyle defaultb, underlineb,
    /** Button version of menut. */
    menub;

    /** Default text button style - gray corners at 45 degrees. */
    public static TextButtonStyle defaultt,
    /** Flat, square, opaque. */
    flatt,
    /** Flat, square, opaque, gray. */
    grayt,
    /** Flat, square, toggleable. */
    flatTogglet,
    /** Flat, square, gray border.*/
    flatBordert,
    /** No background whatsoever, only text. */
    nonet,
    /** Similar to flatToggle, but slightly tweaked for logic. */
    logicTogglet,
    /** Similar to flatToggle, but with a transparent base background. */
    flatToggleMenut,
    /** Used for the main menu and other vertical lists: no background, fading highlight. */
    menut,
    /** Toggle variant of default style. */
    togglet,
    /** Partially transparent square button. */
    cleart,
    /** Clear, square, orange border, toggleable. */
    clearTogglet,
    /** Similar to flatToggle, but without a darker border. */
    fullTogglet,
    /** Toggle-able version of flatBorder. */
    squareTogglet,
    /** Special square button for logic dialogs. */
    logict;

    /** Default image button style - gray corners at 45 degrees. */
    public static ImageButtonStyle defaulti,
    /** Used for research nodes in the tech tree. */
    nodei,
    /** No background, tints the image itself when hovered. */
    emptyi,
    /** Toggleable variant of emptyi */
    emptyTogglei,
    /** Displays border around image when selected; used in placement fragment. */
    selecti,
    /** Pure black version of emptyi, used for logic toolbar. */
    logici,
    /** Used for toolbar in map generation filters. */
    geni,
    /** Gray, toggleable, no background. */
    grayi,
    /** Gray square background, standard behavior. Equivalent to grayt. */
    graySquarei,
    /** Flat, square, black background. */
    flati,
    /** Square border. */
    squarei,
    /** Square border, toggleable. */
    squareTogglei,
    /** Square border, toggleable. */
    grayTogglei,
    /** No background unless focused, no border. */
    clearNonei,
    /** Partially transparent black background. */
    cleari,
    /** Toggleable variant of cleari. */
    clearTogglei,
    /** clearNone, but toggleable. */
    clearNoneTogglei;

    public static ScrollPaneStyle defaultPane, horizontalPane, smallPane, noBarPane;
    public static SliderStyle defaultSlider;
    public static LabelStyle defaultLabel, outlineLabel, techLabel, monoLabel;
    public static TextFieldStyle defaultField, nodeField, areaField, nodeArea;
    public static CheckBoxStyle defaultCheck;
    public static DialogStyle defaultDialog, fullDialog;
    public static TreeStyle defaultTree;

    public static void load(){
        var whiteui = (TextureRegionDrawable)Tex.whiteui;

        black = whiteui.tint(0.05f, 0.044f, 0.034f, 1f);
        black9 = whiteui.tint(0.05f, 0.044f, 0.034f, 0.93f);
        black8 = whiteui.tint(0.05f, 0.044f, 0.034f, 0.86f);
        black6 = whiteui.tint(0.05f, 0.044f, 0.034f, 0.66f);
        black5 = whiteui.tint(0.05f, 0.044f, 0.034f, 0.54f);
        black3 = whiteui.tint(0.05f, 0.044f, 0.034f, 0.36f);
        none = whiteui.tint(0f, 0f, 0f, 0f);
        grayPanel = whiteui.tint(Color.valueOf("1c1912"));
        grayPanelDark = whiteui.tint(Color.valueOf("12100b"));
        flatDown = createFlatDown();
        flatOver = whiteui.tint(Color.valueOf("3a3222"));
        accentDrawable = whiteui.tint(Pal.accent);
        fadeLine = new FadeDrawable(0f, 1f, 0f);
        menuDown = whiteui.tint(Pal.accent.r, Pal.accent.g, Pal.accent.b, 0.2f);
        dialogPanel = new DialogDrawable();
        tooltip = createTooltip();

        glideFlat = Glide.over(null, null, whiteui, 0.3f);
        glideButton = Glide.over(button, buttonOver, flatAngled, 0.2f);
        glideButtonUp = Glide.up(button, buttonOver, flatAngled, 0.2f, 0f);
        glideMenu = Glide.over(null, null, whiteui, 1f);
        glideMenuUp = Glide.up(null, null, whiteui, 1f, 0f);
        glideMenuDown = Glide.down(null, null, whiteui, 1f);

        defaultb = new ButtonStyle(){{
            down = buttonDown;
            up = glideButtonUp;
            over = glideButton;
            disabled = buttonDisabled;
        }};

        menub = new ButtonStyle(){{
            up = glideMenuUp;
            over = glideMenu;
            down = glideMenuDown;
        }};

        underlineb = new ButtonStyle(){{
            down = flatOver;
            up = sideline;
            over = sidelineOver;
            checked = flatOver;
        }};

        defaultt = new TextButtonStyle(){{
            over = glideButton;
            disabled = buttonDisabled;
            font = Fonts.def;
            fontColor = Color.white;
            disabledFontColor = Color.gray;
            down = buttonDown;
            up = glideButtonUp;
        }};
        nonet = new TextButtonStyle(){{
            font = Fonts.outline;
            fontColor = Color.lightGray;
            overFontColor = Pal.accent;
            disabledFontColor = Color.gray;
            up = none;
        }};
        flatt = new TextButtonStyle(){{
            over = glideFlat;
            font = Fonts.def;
            fontColor = Color.white;
            disabledFontColor = Color.gray;
            down = flatOver;
            up = black;
        }};
        grayt = new TextButtonStyle(){{
            over = glideFlat;
            font = Fonts.def;
            fontColor = Color.white;
            disabledFontColor = Color.gray;
            disabled = grayPanelDark;
            down = flatOver;
            up = grayPanel;
        }};
        logict = new TextButtonStyle(){{
            over = glideFlat;
            font = Fonts.def;
            fontColor = Color.white;
            disabledFontColor = Color.gray;
            down = flatOver;
            up = underlineWhite;
        }};
        flatBordert = new TextButtonStyle(){{
            down = flatOver;
            up = pane;
            over = flatDownBase;
            font = Fonts.def;
            fontColor = Color.white;
            disabledFontColor = Color.gray;
        }};
        cleart = new TextButtonStyle(){{
            down = flatDown;
            up = none;
            over = glideFlat;
            font = Fonts.def;
            fontColor = Color.white;
            disabledFontColor = Color.gray;
        }};
        flatTogglet = new TextButtonStyle(){{
            font = Fonts.def;
            fontColor = Color.white;
            checked = flatDown;
            down = flatDown;
            up = black;
            over = glideFlat;
            disabled = black;
            disabledFontColor = Color.gray;
        }};
        logicTogglet = new TextButtonStyle(){{
            font = Fonts.outline;
            fontColor = Color.white;
            checked = accentDrawable;
            down = accentDrawable;
            up = black;
            over = glideFlat;
            disabled = black;
            disabledFontColor = Color.gray;
        }};
        flatToggleMenut = new TextButtonStyle(){{
            font = Fonts.def;
            fontColor = Color.white;
            checked = flatDown;
            down = flatDown;
            up = clear;
            over = glideFlat;
            disabled = black;
            disabledFontColor = Color.gray;
        }};
        menut = new TextButtonStyle(){{
            font = Fonts.def;
            fontColor = Color.valueOf("ddd6c6");
            overFontColor = checkedOverFontColor = downFontColor = Glide.ink;
            checkedFontColor = Pal.accent;
            disabledFontColor = Color.gray;
            up = glideMenuUp;
            over = checkedOver = glideMenu;
            down = glideMenuDown;
            checked = menuDown;
        }};
        togglet = new TextButtonStyle(){{
            font = Fonts.def;
            fontColor = Color.white;
            checked = buttonDown;
            down = buttonDown;
            up = glideButtonUp;
            over = glideButton;
            disabled = buttonDisabled;
            disabledFontColor = Color.gray;
        }};
        clearTogglet = new TextButtonStyle(){{
            font = Fonts.def;
            fontColor = Color.white;
            down = flatDown;
            checked = flatDown;
            up = black6;
            over = glideFlat;
            disabled = black;
            disabledFontColor = Color.gray;
        }};
        fullTogglet = new TextButtonStyle(){{
            font = Fonts.def;
            fontColor = Color.white;
            checked = flatOver;
            down = flatOver;
            up = black;
            over = glideFlat;
            disabled = black;
            disabledFontColor = Color.gray;
        }};
        squareTogglet = new TextButtonStyle(){{
            font = Fonts.def;
            fontColor = Color.white;
            checked = flatOver;
            down = flatOver;
            up = pane;
            over = glideFlat;
            disabled = black;
            disabledFontColor = Color.gray;
        }};
        defaulti = new ImageButtonStyle(){{
            down = buttonDown;
            up = glideButtonUp;
            over = glideButton;
            imageDisabledColor = Color.gray;
            imageUpColor = Color.white;
            disabled = buttonDisabled;
        }};
        nodei = new ImageButtonStyle(){{
            up = buttonOver;
            over = buttonDown;
        }};
        emptyi = new ImageButtonStyle(){{
            imageDownColor = Pal.accent;
            imageOverColor = Color.lightGray;
            imageUpColor = Color.white;
        }};
        emptyTogglei = new ImageButtonStyle(){{
            imageCheckedColor = Color.white;
            imageDownColor = Color.white;
            imageUpColor = Color.gray;
            imageDisabledColor = Color.darkGray;
        }};
        selecti = new ImageButtonStyle(){{
            checked = buttonSelect;
            down = buttonSelect;
            over = glideFlat;
            up = none;
        }};
        logici = new ImageButtonStyle(){{
            imageUpColor = Color.black;
        }};
        geni = new ImageButtonStyle(){{
            imageDownColor = Pal.accent;
            imageUpColor = Color.black;
        }};
        grayi = new ImageButtonStyle(){{
            imageUpColor = Color.lightGray;
            imageDownColor = Color.white;
        }};
        graySquarei = new ImageButtonStyle(){{
            imageUpColor = Color.white;
            imageDownColor = Color.lightGray;

            over = glideFlat;
            down = flatOver;
            up = grayPanel;
        }};
        flati = new ImageButtonStyle(){{
            down = flatOver;
            up = black;
            over = glideFlat;
        }};
        squarei = new ImageButtonStyle(){{
            down = whiteui;
            up = pane;
            over = flatDown;
        }};
        clearNonei = new ImageButtonStyle(){{
            down = flatDown;
            up = none;
            over = glideFlat;
            disabled = none;
            imageDisabledColor = Color.gray;
            imageUpColor = Color.white;
        }};
        squareTogglei = new ImageButtonStyle(){{
            down = flatDown;
            checked = flatDown;
            up = black;
            over = glideFlat;
        }};
        grayTogglei = new ImageButtonStyle(){{
            over = glideFlat;
            disabled = grayPanelDark;
            down = flatOver;
            up = grayPanel;
            checked = flatDown;
        }};
        cleari = new ImageButtonStyle(){{
            down = flatDown;
            up = black6;
            over = glideFlat;
            disabled = black6;
            imageDisabledColor = Color.lightGray;
            imageUpColor = Color.white;
        }};
        clearTogglei = new ImageButtonStyle(){{
            down = flatDown;
            checked = flatDown;
            up = black6;
            over = glideFlat;
        }};
        clearNoneTogglei = new ImageButtonStyle(){{
            down = flatDown;
            checked = flatDown;
            up = none;
            over = glideFlat;
        }};

        defaultPane = new ScrollPaneStyle(){{
            vScroll = scroll;
            vScrollKnob = scrollKnobVerticalBlack;
        }};
        horizontalPane = new ScrollPaneStyle(){{
            vScroll = scroll;
            vScrollKnob = scrollKnobVerticalBlack;
            hScroll = scrollHorizontal;
            hScrollKnob = scrollKnobHorizontalBlack;
        }};
        smallPane = new ScrollPaneStyle(){{
            vScroll = clear;
            vScrollKnob = scrollKnobVerticalThin;
        }};
        noBarPane = new ScrollPaneStyle();

        defaultSlider = new SliderStyle(){{
            background = sliderBack;
            knob = sliderKnob;
            knobOver = sliderKnobOver;
            knobDown = sliderKnobDown;
            knobBefore = sliderFill;
        }};

        defaultLabel = new LabelStyle(){{
            font = Fonts.def;
            fontColor = Color.white;
        }};
        outlineLabel = new LabelStyle(){{
            font = Fonts.outline;
            fontColor = Color.white;
        }};
        techLabel = new LabelStyle(){{
            font = Fonts.tech;
            fontColor = Color.white;
        }};
        monoLabel = new LabelStyle(){{
            font = Fonts.monospace;
            fontColor = Color.white;
        }};

        defaultField = new TextFieldStyle(){{
            font = Fonts.def;
            fontColor = Color.white;
            disabledFontColor = Color.gray;
            disabledBackground = underlineDisabled;
            selection = Tex.selection;
            background = underline;
            invalidBackground = underlineRed;
            cursor = Tex.cursor;
            messageFont = Fonts.def;
            messageFontColor = Color.gray;
        }};

        nodeField = new TextFieldStyle(){{
            font = Fonts.def;
            fontColor = Color.white;
            disabledFontColor = Color.gray;
            disabledBackground = underlineDisabled;
            selection = Tex.selection;
            background = underlineWhite;
            invalidBackground = underlineRed;
            cursor = Tex.cursor;
            messageFont = Fonts.def;
            messageFontColor = Color.gray;
        }};

        areaField = new TextFieldStyle(){{
            font = Fonts.def;
            fontColor = Color.white;
            disabledFontColor = Color.gray;
            selection = Tex.selection;
            background = underline;
            cursor = Tex.cursor;
            messageFont = Fonts.def;
            messageFontColor = Color.gray;
        }};

        nodeArea = new TextFieldStyle(){{
            font = Fonts.def;
            fontColor = Color.white;
            disabledFontColor = Color.gray;
            selection = Tex.selection;
            background = underlineWhite;
            cursor = Tex.cursor;
            messageFont = Fonts.def;
            messageFontColor = Color.gray;
        }};

        defaultCheck = new CheckBoxStyle(){{
            checkboxOn = checkOn;
            checkboxOff = checkOff;
            checkboxOnOver = checkOnOver;
            checkboxOver = checkOver;
            checkboxOnDisabled = checkOnDisabled;
            checkboxOffDisabled = checkDisabled;
            font = Fonts.def;
            fontColor = Color.white;
            disabledFontColor = Color.gray;
        }};

        defaultDialog = new DialogStyle(){{
            stageBackground = whiteui.tint(0.05f, 0.044f, 0.034f, 0.9f);
            titleFont = Fonts.def;
            background = dialogPanel;
            titleFontColor = Pal.accent;
        }};
        fullDialog = new DialogStyle(){{
            stageBackground = black;
            titleFont = Fonts.def;
            background = dialogPanel;
            titleFontColor = Pal.accent;
        }};

        defaultTree = new TreeStyle(){{
            plus = Icon.downOpen;
            minus = Icon.upOpen;
            background = black5;
            over = glideFlat;
        }};
    }

    private static Drawable createFlatDown(){
        AtlasRegion region = Core.atlas.find("flat-down-base");
        int[] splits = region.splits;

        ScaledNinePatchDrawable copy = new ScaledNinePatchDrawable(new NinePatch(region, splits[0], splits[1], splits[2], splits[3])){
            public float getLeftWidth(){ return 0; }
            public float getRightWidth(){ return 0; }
            public float getTopHeight(){ return 0; }
            public float getBottomHeight(){ return 0; }
        };
        copy.setMinWidth(0);
        copy.setMinHeight(0);
        copy.setTopHeight(0);
        copy.setRightWidth(0);
        copy.setBottomHeight(0);
        copy.setLeftWidth(0);
        return copy;
    }

    private static Drawable createTooltip(){
        var result = new ScaledNinePatchDrawable((ScaledNinePatchDrawable)Tex.paneSolid);
        result.setLeftWidth(4f);
        result.setRightWidth(4f);
        result.setTopHeight(4f);
        result.setBottomHeight(4f);
        return result;
    }

    /** Draws the current color with a different opacity on the left, in the middle and on the right. */
    private static class FadeDrawable extends BaseDrawable{
        final float left, middle, right;

        FadeDrawable(float left, float middle, float right){
            this.left = left;
            this.middle = middle;
            this.right = right;
        }

        @Override
        public void draw(float x, float y, float width, float height){
            Color base = Draw.getColor();
            float r = base.r, g = base.g, b = base.b, a = base.a;

            float c1 = Color.toFloatBits(r, g, b, a * left), c2 = Color.toFloatBits(r, g, b, a * middle), c3 = Color.toFloatBits(r, g, b, a * right);
            float mid = x + width / 2f, end = x + width, top = y + height;
            Fill.quad(x, y, c1, x, top, c1, mid, top, c2, mid, y, c2);
            Fill.quad(mid, y, c2, mid, top, c2, end, top, c3, end, y, c3);
        }
    }

    /** Has the padding of an empty window, so that the panel does not change the layout of the dialog; the panel is drawn slightly larger than the dialog instead. */
    private static class DialogDrawable extends BaseDrawable{
        static final float pad = 16f;

        DialogDrawable(){
            super(windowEmpty);
        }

        @Override
        public void draw(float x, float y, float width, float height){
            float
            sw = Core.graphics.getWidth() - Core.scene.marginLeft - Core.scene.marginRight,
            sh = Core.graphics.getHeight() - Core.scene.marginTop - Core.scene.marginBottom;

            if(width >= sw - 2f && height >= sh - 2f) return;

            float p = Scl.scl(pad);
            float x1 = Math.max(x - p, 0f), y1 = Math.max(y - p, 0f), x2 = Math.min(x + width + p, Core.graphics.getWidth()), y2 = Math.min(y + height + p, Core.graphics.getHeight());
            Tex.window.draw(x1, y1, x2 - x1, y2 - y1);
        }
    }
}
