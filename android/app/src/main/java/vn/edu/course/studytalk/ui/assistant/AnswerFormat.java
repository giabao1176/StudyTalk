package vn.edu.course.studytalk.ui.assistant;

import java.util.ArrayList;
import java.util.List;

/** A deliberately small plain-text subset. No HTML, images, URLs or executable content. */
final class AnswerFormat {
    enum Type { TEXT, HEADING, BULLET, CODE }

    static final class Block {
        final Type type;
        final String text;

        Block(Type type, String text) {
            this.type = type;
            this.text = text;
        }
    }

    final List<Block> blocks = new ArrayList<>();
    final String code;

    AnswerFormat(String answer) {
        StringBuilder allCode = new StringBuilder();
        StringBuilder current = null;
        for (String line : answer.replace("\r\n", "\n").split("\n", -1)) {
            if (line.trim().startsWith("```")) {
                if (current == null) current = new StringBuilder();
                else {
                    addCode(current, allCode);
                    current = null;
                }
            } else if (current != null) {
                current.append(line).append('\n');
            } else if (line.startsWith("# ") || line.startsWith("## ") || line.startsWith("### ")) {
                blocks.add(new Block(Type.HEADING, line.substring(line.indexOf(' ') + 1)));
            } else if (line.startsWith("- ") || line.startsWith("* ")) {
                blocks.add(new Block(Type.BULLET, line.substring(2)));
            } else {
                blocks.add(new Block(Type.TEXT, line));
            }
        }
        if (current != null) addCode(current, allCode);
        code = allCode.toString();
    }

    private void addCode(StringBuilder current, StringBuilder all) {
        if (current.length() == 0) return;
        current.setLength(current.length() - 1);
        blocks.add(new Block(Type.CODE, current.toString()));
        if (all.length() > 0) all.append("\n\n");
        all.append(current);
    }
}
