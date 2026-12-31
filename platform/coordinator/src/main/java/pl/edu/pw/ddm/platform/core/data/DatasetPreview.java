package pl.edu.pw.ddm.platform.core.data;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

import lombok.SneakyThrows;

/**
 * @param labelCounts null when the dataset has too many labels
 */
record DatasetPreview(List<Column> columns, List<List<String>> rows, Map<String, Long> labelCounts, long samples,
                      int attributesAmount) {

    private static final int MAX_ROWS = 100;
    private static final int MAX_ATTRIBUTES = 20;
    private static final int MAX_LABELS = 100;

    /**
     * @param attribute number of the attribute, not counting the id and the label
     */
    record Column(String role, Integer attribute) {
    }

    private record Line(long number, String text) {
    }

    @SneakyThrows
    static DatasetPreview of(DataLoader.DataDesc data, String part, int rows) {
        if (rows < 1 || rows > MAX_ROWS) {
            throw new IllegalArgumentException("Rows must be between 1 and " + MAX_ROWS + ", not " + rows);
        }
        Picker picker = switch (part) {
            case "head" -> new Head(rows);
            case "tail" -> new Tail(rows);
            case "random" -> new Sample(rows, new Random());
            default -> throw new IllegalArgumentException("Part must be head, tail or random, not " + part);
        };

        var labels = read(data, picker);
        var picked = picker.picked()
                .stream()
                .map(line -> line.text().split(data.getSeparator()))
                .toList();
        var indexes = shownIndexes(data, picked.isEmpty() ? 0 : picked.getFirst().length);
        return new DatasetPreview(columns(data, indexes),
                picked.stream().map(values -> values(values, indexes)).toList(),
                labels, data.getNumberOfSamples(), data.getAttributesAmount());
    }

    private static Map<String, Long> read(DataLoader.DataDesc data, Picker picker) throws IOException {
        var labels = new TreeMap<String, Long>();
        boolean count = data.getLabelIndex() != null;
        long number = 0;
        for (String file : data.getLocation().getFilesLocations()) {
            try (var reader = Files.newBufferedReader(Path.of(file))) {
                String text;
                while ((text = reader.readLine()) != null) {
                    if (text.isBlank()) {
                        continue;
                    }
                    picker.offer(new Line(number++, text));
                    if (count) {
                        var values = text.split(data.getSeparator(), data.getLabelIndex() + 2);
                        if (values.length > data.getLabelIndex()) {
                            labels.merge(values[data.getLabelIndex()], 1L, Long::sum);
                            count = labels.size() <= MAX_LABELS;
                        }
                    }
                }
            }
        }
        return count ? labels : null;
    }

    private static List<Integer> shownIndexes(DataLoader.DataDesc data, int length) {
        var indexes = new ArrayList<Integer>();
        int attributes = 0;
        for (int i = 0; i < length; ++i) {
            if (isId(data, i) || isLabel(data, i) || attributes++ < MAX_ATTRIBUTES) {
                indexes.add(i);
            }
        }
        return indexes;
    }

    private static List<Column> columns(DataLoader.DataDesc data, List<Integer> indexes) {
        var columns = new ArrayList<Column>();
        int attribute = 0;
        for (int index : indexes) {
            if (isId(data, index)) {
                columns.add(new Column("id", null));
            } else if (isLabel(data, index)) {
                columns.add(new Column("label", null));
            } else {
                columns.add(new Column("attribute", attribute++));
            }
        }
        return columns;
    }

    private static List<String> values(String[] values, List<Integer> indexes) {
        return indexes.stream()
                .map(index -> index < values.length ? values[index] : "")
                .toList();
    }

    private static boolean isId(DataLoader.DataDesc data, int index) {
        return data.getIdIndex() != null && data.getIdIndex() == index;
    }

    private static boolean isLabel(DataLoader.DataDesc data, int index) {
        return data.getLabelIndex() != null && data.getLabelIndex() == index;
    }

    private interface Picker {

        void offer(Line line);

        List<Line> picked();
    }

    private record Head(int rows, List<Line> lines) implements Picker {

        Head(int rows) {
            this(rows, new ArrayList<>());
        }

        @Override
        public void offer(Line line) {
            if (lines.size() < rows) {
                lines.add(line);
            }
        }

        @Override
        public List<Line> picked() {
            return lines;
        }
    }

    private record Tail(int rows, Deque<Line> lines) implements Picker {

        Tail(int rows) {
            this(rows, new ArrayDeque<>());
        }

        @Override
        public void offer(Line line) {
            if (lines.size() == rows) {
                lines.removeFirst();
            }
            lines.addLast(line);
        }

        @Override
        public List<Line> picked() {
            return List.copyOf(lines);
        }
    }

    private record Sample(int rows, Random random, List<Line> lines) implements Picker {

        Sample(int rows, Random random) {
            this(rows, random, new ArrayList<>());
        }

        @Override
        public void offer(Line line) {
            if (lines.size() < rows) {
                lines.add(line);
            } else {
                long place = random.nextLong(line.number() + 1);
                if (place < rows) {
                    lines.set((int) place, line);
                }
            }
        }

        @Override
        public List<Line> picked() {
            return lines.stream()
                    .sorted(Comparator.comparingLong(Line::number))
                    .toList();
        }
    }

}
