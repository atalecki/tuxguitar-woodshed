package app.tuxguitar.app.tools.custom;

import java.util.function.BooleanSupplier;

public class TGCustomTool {

	private String name;
	private String action;
	private BooleanSupplier enabled;
	private BooleanSupplier active;

	public TGCustomTool(String name, String action) {
		this(name, action, () -> true, () -> false);
	}

	// enabled: whether its Tools menu item can be chosen, asked each time the menus update; active: whether what it does
	// is under way, asked each time the tool bar updates
	public TGCustomTool(String name, String action, BooleanSupplier enabled, BooleanSupplier active) {
		this.name = name;
		this.action = action;
		this.enabled = enabled;
		this.active = active;
	}

	public String getName() {
		return this.name;
	}

	public String getAction() {
		return this.action;
	}

	public boolean isEnabled() {
		return this.enabled.getAsBoolean();
	}

	public boolean isActive() {
		return this.active.getAsBoolean();
	}

}
