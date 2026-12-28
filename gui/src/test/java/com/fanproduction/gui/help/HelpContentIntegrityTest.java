package com.fanproduction.gui.help;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * US10.9: целостность Markdown-справки Help Center (resources/help).
 */
class HelpContentIntegrityTest {

    private static String read(String path) throws Exception {
        try (InputStream in = HelpContentIntegrityTest.class.getResourceAsStream(path)) {
            assertThat(in).as("ресурс %s", path).isNotNull();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void indexFilesFrontMatterAndLinksAreConsistent() throws Exception {
        List<String> ids = new ArrayList<>();
        for (String line : read("/help/index.txt").split("\\R")) {
            if (!line.isBlank()) ids.add(line.trim());
        }
        assertThat(ids).isNotEmpty();
        assertThat(new HashSet<>(ids)).hasSameSizeAs(ids);

        Set<String> known = new HashSet<>(ids);
        List<String> problems = new ArrayList<>();
        Pattern link = Pattern.compile("\\[([^\\]]+)\\]\\(help:([^)]+)\\)");
        for (String id : ids) {
            String md = read("/help/" + id + ".md");
            if (!md.startsWith("---")) {
                problems.add(id + ": нет front matter");
                continue;
            }
            int end = md.indexOf("\n---", 3);
            if (end < 0) {
                problems.add(id + ": front matter не закрыт");
                continue;
            }
            String meta = md.substring(3, end);
            String fileId = null;
            String title = null;
            String parent = null;
            for (String line : meta.split("\\R")) {
                int p = line.indexOf(':');
                if (p < 0) continue;
                String k = line.substring(0, p).trim();
                String v = line.substring(p + 1).trim();
                if (k.equals("id")) fileId = v;
                else if (k.equals("title")) title = v;
                else if (k.equals("parent")) parent = v.isEmpty() ? null : v;
            }
            if (!id.equals(fileId)) problems.add(id + ": id во front matter = " + fileId);
            if (title == null || title.isBlank()) problems.add(id + ": пустой title");
            if (parent != null && !known.contains(parent)) problems.add(id + ": неизвестный parent " + parent);

            Matcher m = link.matcher(md);
            while (m.find()) {
                if (!known.contains(m.group(2))) problems.add(id + ": битая ссылка " + m.group(2));
            }
            if (md.contains("[[") && md.contains("|templates")) {
                problems.add(id + ": остался старый синтаксис ссылок [[...|id]]");
            }
        }
        assertThat(problems).as("проблемы справки").isEmpty();
    }
}
