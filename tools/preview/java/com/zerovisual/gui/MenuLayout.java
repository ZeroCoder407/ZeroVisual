package com.zerovisual.gui;

import com.google.gson.*;
import com.zerovisual.ZeroVisualClient;
import com.zerovisual.module.Module;
import com.zerovisual.module.impl.hud.HudStyle;
import com.zerovisual.render.ColorUtil;
import com.zerovisual.render.Render2D;
import java.util.*;
import static java.lang.Math.*;

final class MenuLayout {
	private static final Set<String> favorites = new LinkedHashSet<>();
	private final List<Panel> tabs = new ArrayList<>();
	private final List<ModuleButton> items = new ArrayList<>();
	private final List<ModuleButton> dock = new ArrayList<>();
	private ModuleButton selected;
	private int tab, cols, rows, first;
	private float x,y,w,h,main,top,cell,row,right,detail,bottom,scroll,limit;
	private boolean orbit,stars,showDock,showDescriptions;
	private String query = "";
	private long started;
	float offsetX, offset, scale, alpha, phase;

	static HudStyle style() { return ZeroVisualClient.get().modules().get(HudStyle.class); }
	static boolean classic() { return "Classic".equals(style().layout.get()); }

	static void save(JsonObject json) {
		JsonArray a = new JsonArray();
		for (String name : favorites) a.add(new JsonPrimitive(name));
		json.add("favorites",a);
	}

	static void load(JsonObject json) {
		favorites.clear();
		if (json != null && json.has("favorites") && json.get("favorites").isJsonArray())
			for (JsonElement e : json.getAsJsonArray("favorites"))
				if (e.isJsonPrimitive()) favorites.add(e.getAsString());
	}

	void animate() {
		if (started == 0) started = System.nanoTime();
		String mode = style().motion.get();
		phase = mode.equals("None") ? 1 : min(1,(System.nanoTime()-started)*1e-9f*style().speed.getFloat()/.32f);
		float q = 1-phase;
		alpha = 1-q*q*q;
		offsetX = offset = 0;
		if (mode.equals("Slide")) {
			float distance = 48*q*q;
			switch (style().direction.get()) {
				case "Left": offsetX = -distance; break;
				case "Right": offsetX = distance; break;
				case "Top": offset = -distance; break;
				default: offset = distance;
			}
		}
		scale = 1;
		if (mode.equals("Spring")) scale += .14f*q*q*(float)-cos(phase*9);
		if (mode.equals("Zoom")) scale -= .18f*q*q*q;
		if (mode.equals("Liquid")) {
			scale -= .09f*q*(float)cos(phase*7);
			offset = 16*q*(float)sin(phase*6);
		}
		float strength = style().intensity.getFloat();
		offset *= strength;
		offsetX *= strength;
		scale = 1 + (scale - 1)*strength;
	}

	static int spacing() {
		switch (style().density.get()) {
			case "Compact": return -2;
			case "Roomy": return 4;
			default: return 0;
		}
	}

	static int highlight() {
		switch (style().palette.get()) {
			case "Ocean": return 0xFF198DD7;
			case "Sakura": return 0xFFD85587;
			case "Mint": return 0xFF119F83;
			case "Sunset": return 0xFFEA6639;
			case "Custom": return style().menuAccent.get() | 0xFF000000;
			default: return Theme.accent();
		}
	}

	static boolean light() { return style().appearance.is("Light"); }
	static int ink() { return light() ? 0xFF171F34 : Theme.TEXT; }
	static int muted() { return light() ? 0xFF45516B : 0xFFC7CBDE; }
	static int readable(int accent) {
		return light() ? ColorUtil.lerp(accent,0xFF09132E,.49f) : ColorUtil.lerp(accent,0xFFFFFFFF,.43f);
	}

	private static int alpha(int color,float value) { return ColorUtil.withAlpha(color,min(1,max(0,value))); }
	private static int mix(int a,int b,float t) { return ColorUtil.lerp(a,b,t); }

	static void panel(MenuCanvas c,float x,float y,float w,float h) {
		surface(c,x,y,w,h,min(style().menuRadius.getFloat(),h/2),style().menuOpacity.getFloat(),true);
	}

	static void surface(MenuCanvas c,float x,float y,float w,float h,float r,float opacity) {
		surface(c,x,y,w,h,r,opacity,false);
	}

	private static void wash(MenuCanvas c,float x,float y,float w,float h,float r,int a,int b,int side,float opacity,float amount) {
		Render2D.gradientV(c.ctx,x,y,w,h,r,alpha(a,opacity),alpha(b,opacity));
		if (amount>0) Render2D.gradientH(c.ctx,x,y,w,h,r,alpha(side,0),alpha(side,opacity*amount));
	}

	private static void surface(MenuCanvas c,float x,float y,float w,float h,float r,float opacity,boolean menu) {
		HudStyle s=style();
		String mode=s.appearance.get();
		boolean neon=mode.equals("Neon"), minimal=mode.equals("Minimal"), liquid=mode.equals("Liquid Glass");
		boolean usePalette=menu && !s.palette.is("Default");
		boolean custom=usePalette && s.palette.is("Custom");
		int accent=menu?highlight():Theme.accent();
		float amount=menu?s.gradient.getFloat():1;
		int start=custom?s.panelStart.get():mix(0xFF191D31,accent,usePalette?.32f:.12f);
		int end=custom?s.panelEnd.get():mix(0xFF080A14,accent,.05f);
		int side=custom?mix(end,start,.35f):mix(0xFF18445D,accent,.45f);
		String border=menu?s.border.get():"Auto";
		boolean auto=border.equals("Auto");
		if(minimal)r=min(4,r);
		if (s.shadow.get() && !minimal && !mode.equals("AMOLED")) {

			if (!liquid) Render2D.shadow(c.ctx,x,y+3,w,h,r,12,alpha(0,opacity*.48f));
			if (neon) Render2D.shadow(c.ctx,x,y,w,h,r,9,alpha(accent,.52f*opacity));
		}
		switch(mode) {
			case "Liquid Glass":
				int tint=mix(0xFF0A1426,accent,usePalette?.24f:.075f);
				int top=alpha(custom?start:tint,opacity);
				int base=alpha(custom?end:0xFF070D1B,opacity);
				if (!menu || !Render2D.glass(c.ctx,x,y,w,h,r,s.refraction.getFloat(),top,base))
					wash(c,x,y,w,h,r,tint,end,side,opacity*.78f,.18f);
				Render2D.gradientH(c.ctx,x,y,w,h,r,alpha(0xFFBADFFF,.075f*amount*opacity),alpha(accent,.11f*amount*opacity));
				if(auto) {
					Render2D.outline(c.ctx,x,y,w,h,r,.72f,alpha(0xFFE3F3FF,.51f*opacity));
					if (w>8 && h>8) Render2D.outline(c.ctx,x+1.3f,y+1.3f,w-2.6f,h-2.6f,max(0,r-1.3f),.9f,0x2388CFFF);
				}
				break;
			case "Frosted Glass":
				wash(c,x,y,w,h,r,mix(start,0xFFBBD8F5,.22f),mix(end,0xFF536281,.31f),side,opacity*.93f,.24f*amount);
				if(auto) Render2D.outline(c.ctx,x,y,w,h,r,.85f,0x54EBF6FF);
				break;
			case "Aurora":
				double t=(System.nanoTime()%120000000000L)*6.283185307/120000000000.0*s.flow.getInt();
				int north=mix(0xFF147D90,accent,.5f+.42f*(float)sin(t));
				int south=mix(0xFF933784,accent,.5f+.42f*(float)cos(t));
				wash(c,x,y,w,h,r,mix(start,north,.44f*amount),end,south,opacity,(.42f+.15f*(float)sin(t))*amount);
				Render2D.gradientV(c.ctx,x,y,w,h,r,alpha(0xFF070921,0),alpha(0xFF070921,.5f*opacity));
				if(auto) Render2D.outline(c.ctx,x,y,w,h,r,1,alpha(mix(north,south,.5f),.72f));
				break;
			case "Neon":
				wash(c,x,y,w,h,r,0xFF070913,0xFF04040B,accent,opacity,.11f*amount);
				if(auto) Render2D.outline(c.ctx,x,y,w,h,r,1,accent);
				break;
			case "AMOLED":
				c.box(x,y,w,h,r,0xFF000000);
				if(auto) Render2D.outline(c.ctx,x,y,w,h,r,.75f,0xFF282831);
				break;
			case "Minimal":
				c.box(x,y,w,h,r,alpha(mix(0xFF191B23,accent,usePalette?.12f:0),opacity));
				break;
			case "Light":
				wash(c,x,y,w,h,r,0xFFFDFEFF,0xFFE4EBF7,accent,max(.94f,opacity),.11f*amount);
				if(auto) Render2D.outline(c.ctx,x,y,w,h,r,1,0xDDFFFFFF);
				break;
			default:
				if (usePalette) wash(c,x,y,w,h,r,mix(end,start,min(1,amount)),end,side,opacity,.2f*amount);
				else c.box(x,y,w,h,r,alpha(0xFF10101B,opacity));
				if(auto) Render2D.outline(c.ctx,x,y,w,h,r,1,0x22FFFFFF);
		}
		if(border.equals("Thin") || border.equals("Bold")) Render2D.outline(c.ctx,x,y,w,h,r,border.equals("Bold")?2:1,accent);
	}

	private static void tile(MenuCanvas c,float l,float t,float w,float h,boolean selected,boolean hover,int accent) {
		String mode=style().appearance.get();
		float r=min(7,style().menuRadius.getFloat()*.72f);
		if(mode.equals("Minimal")) {
			if(hover||selected)c.box(l,t,w,h,3,alpha(accent,hover?.17f:.1f));
			else c.box(l+4,t+h-1,w-8,.65f,0,0x2AFFFFFF);
			if(selected)c.box(l,t+3,2,h-6,1,accent);
			return;
		}
		if(mode.equals("AMOLED")) {
			c.box(l,t,w,h,r,hover?0xFF151519:0xFF000000);
			Render2D.outline(c.ctx,l,t,w,h,r,.8f,selected?accent:0xFF25252D);
			return;
		}
		boolean glass=mode.endsWith("Glass");
		int base=light()?0xFFFEFEFF:mode.equals("Neon")?0xFF080913:0xFF101322;
		float a=glass?.55f:light()?.84f:.79f;
		int color=mix(base,accent,selected?.22f:hover?.15f:.015f);
		Render2D.gradientV(c.ctx,l,t,w,h,r,alpha(color,a),alpha(mix(base,color,.55f),a+.08f));
		if(selected||glass||light()||hover)
			Render2D.outline(c.ctx,l,t,w,h,r,selected?1:.65f,selected?accent:light()?0x21405C8D: hover?0x70FFFFFF:0x32FFFFFF);
	}

	static String fit(String text,float width) {
		if (Render2D.textWidth(text)<=width) return text;
		int a=0,b=text.length();
		while (a<b) {
			int mid=(a+b+1)/2;
			if (Render2D.textWidth(text.substring(0,mid)+"...")<=width) a=mid;
			else b=mid-1;
		}
		return text.substring(0,a)+"...";
	}

	static void secondary(MenuCanvas c,float x,float y,float w,float h) {
		if (!style().applyHud.get() || style().appearance.get().equals("Original")) {
			c.box(x,y,w,h,12,Theme.BACKGROUND);
			return;
		}
		surface(c,x,y,w,h,12,style().opacity.getFloat());
		if (style().appearance.get().equals("Light")) c.box(x+2,y+2,w-4,h-4,10,0xFF343749);
	}

	private boolean inside(double a,double b,float l,float t,float width,float height) {
		return a>=l && b>=t && a<l+width && b<t+height;
	}

	void render(MenuCanvas c,List<Panel> panels,int width,int height,String search,double mx,double my) {
		if (tabs.isEmpty() || !panels.contains(tabs.get(0))) {
			tabs.clear();
			tabs.addAll(panels);
			tabs.sort(Comparator.comparingInt(p -> p.category.ordinal()));
			selected=null;
		}
		orbit = "Orbit".equals(style().layout.get());
		showDock=orbit && style().showDock.get();
		showDescriptions=!orbit && style().descriptions.get();
		float factor=style().windowSize.is("Small")?.82f:style().windowSize.is("Wide")?1.2f:1;
		boolean full=style().windowSize.is("Full");
		w=full?width-12:min(width-12,(orbit?630:710)*factor);
		h=full?height-58:min(height-58,386*factor);
		x=(width-w)/2; y=(height-46-h)/2;
		float nav = orbit ? 0 : w<460 ? 30 : 98;
		main=x+nav+9; top=y+38; bottom=y+h-(showDock?34:10);
		detail=min(204,max(136,w*.33f));
		right=x+w-detail-9;
		float space=right-main-7;
		cols=orbit ? 1 : max(1,(int)(space/122));
		if (!orbit && !style().columns.is("Auto"))
			cols=max(1,min((int)(space/104),Integer.parseInt(style().columns.get())));
		cell=space/cols;
		row=(showDescriptions?53:24)+spacing();
		rows=max(1,(int)((bottom-top)/row));
		if (!search.equals(query)) { first=0; query=search; }
		items.clear(); dock.clear();
		for (Panel panel:tabs) {
			for (ModuleButton b:panel.visibleButtons("")) {
				boolean star=favorites.contains(b.getModule().getName());
				if (star) dock.add(b);
				if (!search.isEmpty() ? b.getModule().getName().toLowerCase(Locale.ROOT).contains(search.toLowerCase(Locale.ROOT))
					: stars ? star : panel==tabs.get(tab)) items.add(b);
			}
		}
		if (!items.contains(selected)) choose(items.isEmpty()?null:items.get(0));
		first=max(0,min(first,(items.size()+cols-1)/cols-rows));
		panel(c,x,y,w,h);
		int ink=style().appearance.get().equals("Light")?0xFF202032:Theme.TEXT;
		int accent=highlight();
		int bright=readable(accent);
		if (!orbit) Render2D.text(c.ctx,nav<50?"Z":"ZeroVisual",x+12,y+14,ink);
		float step=(w-16)/(tabs.size()+1);
		for(int i=0;i<=tabs.size();i++) {
			float tx=orbit?x+8+i*step:x+6,ty=orbit?y+7:top+i*20;
			float tw=orbit?step-3:nav-8;
			boolean active=stars?i==tabs.size():i==tab;
			String name=i==tabs.size()?"\u2605":tw<55?tabs.get(i).category.getIcon():tabs.get(i).category.getDisplayName();
			if(active) {
				if(style().appearance.is("Neon")) Render2D.shadow(c.ctx,tx,ty,tw,18,6,5,alpha(accent,.48f));
				Render2D.gradientH(c.ctx,tx,ty,tw,18,6,mix(accent,0xFF10152C,.2f),accent);
				Render2D.outline(c.ctx,tx,ty,tw,18,6,.7f,light()?0x55304569:0x81FFFFFF);
			} else {
				boolean hover=inside(mx,my,tx,ty,tw,18);
				int base=light()?0xFFE1EAF6:0xFF18233A;
				int fill=hover?mix(base,accent,light()?.18f:.36f):base;
				c.box(tx,ty,tw,18,6,alpha(fill,hover?.94f:.68f));
				int border=hover?accent:light()?0x60405C8D:0x59D6E6FF;
				Render2D.outline(c.ctx,tx,ty,tw,18,6,hover?1f:.7f,border);
			}
			Render2D.centeredText(c.ctx,fit(name,tw-3),tx+tw/2,ty+5,active?Theme.TEXT:ink);
		}
		if(!orbit) Render2D.text(c.ctx,fit((stars?"\u2605":tabs.get(tab).category.getDisplayName())+"  /  "+items.size(),space),main+4,y+14,ink);
		boolean cascade=style().motion.get().equals("Cascade");
		for(int j=0;j<rows*cols && first*cols+j<items.size();j++) {
			ModuleButton b=items.get(first*cols+j);
			Module m=b.getModule();
			float l=main+j%cols*cell,t=top+j/cols*row;
			if(cascade && phase<1) t+=max(0,1-2*phase+j/(float)(rows*cols))*12*style().intensity.getFloat();
			boolean hover=inside(mx,my,l,t,cell-4,row-4);
			tile(c,l,t,cell-4,row-4,b==selected,hover,accent);
			Render2D.text(c.ctx,fit(m.getName(),cell-49),l+7,t+6,m.isEnabled()?bright:ink);
			if(m.isToggleable()) {
				int fill=m.isEnabled()?accent:light()?0xFFBFC8DA:0xFF555564;
				if(style().switches.is("Dot")) Render2D.circle(c.ctx,l+cell-16,t+10,4,fill);
				else {
					boolean square=style().switches.is("Square");
					c.box(l+cell-25,t+6,15,8,square?1:4,fill);
					c.box(l+cell-(m.isEnabled()?17:24),t+7,6,6,square?1:3,0xFFFFFFFF);
				}
			}
			Render2D.centeredText(c.ctx,favorites.contains(m.getName())?"\u2605":"+",l+cell-34,t+6,muted());
			if(showDescriptions) {
				String desc=m.getDescription();
				String line=fit(desc,cell-18);
				int cut=desc.length();
				if (!desc.equals(line)) {
					cut=max(1,line.length()-3);
					int spaceAt=desc.lastIndexOf(' ',cut);
					if(spaceAt>0) cut=spaceAt;
					line=desc.substring(0,cut);
				}
				Render2D.text(c.ctx,line,l+7,t+21,muted());
				if(!desc.equals(line)) Render2D.text(c.ctx,fit(desc.substring(cut).trim(),cell-18),l+7,t+33,muted());
			}
		}
		int lines=(items.size()+cols-1)/cols;
		if(lines>rows)c.box(right-9,top+first*row*rows/lines,2,row*rows*rows/lines,1,accent);
		if(showDock) {
			c.box(x+9,bottom+2,w-18,23,7,light()?0xBAFFFFFF:0xB0111122);
			c.label("\u2605",x+22,bottom+13);
			if(dock.isEmpty()) Render2D.text(c.ctx,fit(c.tr("pin"),w-56),x+38,bottom+9,muted());
			for(int i=0;i<dock.size() && 38+85*(i+1)<w;i++)
				c.label(fit(dock.get(i).getModule().getName(),80),x+75+85*i,bottom+13);
		}
		if(selected==null) {
			Render2D.text(c.ctx,fit(c.tr(stars && search.isEmpty()?"pin":"empty"),space-4),main,top+8,ink);
			return;
		}
		int settings=light()?0xEAF9FBFF:style().appearance.is("AMOLED")?0xFF000000:
			style().appearance.get().endsWith("Glass")?0x9C0C1021:0xD80D0E19;
		c.box(right,top,detail,bottom-top,7,settings);
		if (!style().appearance.is("Minimal")) Render2D.outline(c.ctx,right,top,detail,bottom-top,7,.75f,light()?0x27405C8D:0x30FFFFFF);
		Render2D.text(c.ctx,fit(selected.getModule().getName(),detail-20),right+9,top+9,bright);
		limit=max(0,selected.settingsHeight()-(bottom-top-25));
		scroll=min(limit,scroll);
		c.clip((int)right,(int)top+23,(int)detail,(int)(bottom-top)-24);
		try { selected.details(c.ctx,right+9,top+26-scroll,detail-18,mx,my); }
		finally { c.endClip(); }
		if(limit>0)c.box(right+detail-4,top+24+(bottom-top-42)*scroll/limit,2,16,1,accent);
	}

	private void choose(ModuleButton b) { selected=b; scroll=0; }

	boolean click(double a,double b,int button) {
		if(tabs.isEmpty())return true;
		float step=(w-16)/(tabs.size()+1);
		if(orbit?inside(a,b,x+8,y+7,w-16,18):inside(a,b,x+6,top,main-x-10,20*(tabs.size()+1))) {
			int i=orbit?(int)((a-x-8)/step):(int)((b-top)/20);
			stars=i>=tabs.size();
			if(!stars)tab=i;
			first=0;
			return true;
		}
		if(showDock && inside(a,b,x+33,bottom+2,w-44,23)) {
			int i=(int)((a-x-33)/85);
			if(i<dock.size() && 38+85*(i+1)<w){stars=true;choose(dock.get(i));first=0;}
			return true;
		}
		if(inside(a,b,main,top,cols*cell,rows*row)) {
			int i=(first+(int)((b-top)/row))*cols+(int)((a-main)/cell);
			if(i<items.size()) {
				ModuleButton entry=items.get(i);
				Module m=entry.getModule();
				double end=cell-(a-main)%cell;
				if(button==2 || button==0 && end>=27 && end<41) {
					if(!favorites.remove(m.getName()))favorites.add(m.getName());
				} else {
					choose(entry);
					if(button==0 && end<27 && m.isToggleable())m.toggle();
				}
			}
		} else if(selected!=null && inside(a,b,right,top+23,detail,bottom-top-24))
			selected.clickDetails(a,b,button);
		return true;
	}

	boolean scroll(double a,double b,double delta) {
		if(a>=right)scroll=max(0,min(limit,scroll-(float)delta*23));
		else first=max(0,first-(int)signum(delta));
		return true;
	}
}
