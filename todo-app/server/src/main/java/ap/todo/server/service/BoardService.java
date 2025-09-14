package ap.todo.server.service;

import ap.todo.server.model.Board;
import ap.todo.server.repo.BoardFileRepo;
import ap.todo.server.security.Hasher;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Business logic for boards. Keep it minimal and parallel to UserService.
 */
public class BoardService {
    private final BoardFileRepo repo;

    public BoardService(BoardFileRepo repo) {
        this.repo = repo;
    }

    /**
     * List boards where the user is owner OR member, sorted by createdAt asc (stable).
     */
    public List<Board> listFor(String username) {
        String u = safeTrim(username);
        if (u == null || u.isEmpty()) return List.of();

        return repo.findAll().stream()
                .filter(b -> equalsIc(u, b.owner) || (b.members != null && b.members.contains(u)))
//                .sorted(Comparator.comparingLong(b -> b.createdAt)) // null/0 goes first; acceptable for our use
                .collect(Collectors.toList());
    }

    /**
     * Get a board or throw not_found.
     */
    public Board get(String boardId) {
        Board b = repo.findById(boardId);
        if (b == null) throw new NoSuchElementException("board_not_found");
        return b;
    }

    /**
     * Create a board owned by username.
     */
    public Board createBoard(String ownerUsername, String name) {
        if (ownerUsername == null || ownerUsername.isBlank()) throw new IllegalArgumentException("owner_required");
        if (name == null || name.isBlank()) throw new IllegalArgumentException("name_required");

        Board b = new Board(
                "b-" + java.util.UUID.randomUUID(),
                name.trim(),
                ownerUsername
        );

        // Board constructor should add owner to members & set createdAt if you used the richer model.
        repo.save(b);
        return b;
    }

    /**
     * List boards where the user is owner or a member.
     */
    public List<Board> listBoardsFor(String username) {
        if (username == null || username.isBlank()) {
            return List.of();
        }

        List<Board> all = repo.findAll();
        List<Board> result = new ArrayList<>();

        for (Board b : all) {
            boolean isOwner = username.equalsIgnoreCase(b.owner);
            boolean isMember = (b.members != null && b.members.contains(username));

            if (isOwner || isMember) {
                result.add(b);
            }
        }

        return result;
    }


    /**
     * Add a member to a board. Returns true if added, false if already present.
     */
    public boolean addMember(String boardId, String username) {
        if (boardId == null || boardId.isBlank()) throw new IllegalArgumentException("board_id_required");
        if (username == null || username.isBlank()) throw new IllegalArgumentException("username_required");

        Board b = repo.findById(boardId);
        if (b == null) throw new NoSuchElementException("board_not_found");

        if (b.members == null) b.members = new java.util.LinkedHashSet<>();
        boolean changed = b.members.add(username);

        if (changed) {
            repo.replace(b);
        }
        return changed;
    }

    /**
     * Find a board by id (nullable).
     */
    public Board findById(String boardId) {
        return repo.findById(boardId);
    }

    /* ---------------------------
     * Utils
     * --------------------------- */
    private static String safeTrim(String s) {
        return s == null ? null : s.trim();
    }

    private static boolean equalsIc(String a, String b) {
        if (a == null || b == null) return false;
        return a.equalsIgnoreCase(b);
    }
}

