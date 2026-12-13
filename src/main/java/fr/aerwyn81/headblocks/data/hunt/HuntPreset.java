package fr.aerwyn81.headblocks.data.hunt;

import java.util.List;

public record HuntPreset(String name, String displayName, String icon, List<String> description,
                         List<String> behaviors) {
}
