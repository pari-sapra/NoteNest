package model;

import util.Pair;

import java.util.ArrayList;
import java.util.List;

/** Outcome of reading a CSV file: the valid draft notes and the rejected rows (line number, reason). */
public class CsvImportResult {
    private int totalRows = 0;
    private int imported = 0;
    private final List<Note> valid = new ArrayList<>();
    private final List<Pair<Integer, String>> rejected = new ArrayList<>();

    public void countRow() { totalRows++; }
    public void addValid(Note note) { valid.add(note); }
    public void addRejected(int line, String reason) { rejected.add(new Pair<>(line, reason)); }
    public void setImported(int imported) { this.imported = imported; }

    public int getTotalRows() { return totalRows; }
    public int getImported() { return imported; }
    public List<Note> getValid() { return valid; }
    public List<Pair<Integer, String>> getRejected() { return rejected; }
}
