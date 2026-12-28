package app.tuxguitar.app.tools.custom;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;

public class TGCustomToolManager {

	private static TGCustomToolManager instance;

	private List<TGCustomTool> tools;

	public TGCustomToolManager(){
		this.tools = new ArrayList<TGCustomTool>();
	}

	public static TGCustomToolManager instance(){
		if(instance == null){
			instance = new TGCustomToolManager();
		}
		return instance;
	}

	public void addCustomTool(TGCustomTool tool){
		this.tools.add(tool);
	}

	public void removeCustomTool(TGCustomTool tool){
		this.tools.remove(tool);
	}

	// the tool running the action; none when no plugin connected offers it
	public Optional<TGCustomTool> find(String action) {
		return this.tools.stream().filter(tool -> tool.getAction().equals(action)).findFirst();
	}

	public Iterator<TGCustomTool> getCustomTools(){
		return this.tools.iterator();
	}

}
