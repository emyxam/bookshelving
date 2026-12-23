package com.example.stephenking.web;

import com.example.stephenking.model.Book;
import com.example.stephenking.reading.ReadingService;
import com.example.stephenking.service.BookService;
import com.example.stephenking.service.BookService.ReadFilter;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Set;

@Controller
public class BookController {

    private final BookService bookService;
    private final ReadingService readingService;

    public BookController(BookService bookService, ReadingService readingService) {
        this.bookService = bookService;
        this.readingService = readingService;
    }

    @GetMapping("/")
    public String home() {
        return "redirect:/books";
    }

    @GetMapping("/books")
    public String list(@RequestParam(required = false) String q,
                       @RequestParam(defaultValue = "year") String sort,
                       @RequestParam(defaultValue = "all") String status,
                       HttpServletRequest request,
                       Model model) {
        Set<Integer> readIds = readingService.readBookIds();
        ReadFilter filter = ReadFilter.parse(status);
        List<Book> books = bookService.findBooks(q, sort, filter, readIds);
        int total = bookService.allBooks().size();

        model.addAttribute("books", books);
        model.addAttribute("readIds", readIds);
        model.addAttribute("readCount", readIds.size());
        model.addAttribute("total", total);
        model.addAttribute("q", q);
        model.addAttribute("sort", sort);
        model.addAttribute("status", filter.name().toLowerCase());
        // Pour revenir sur la même liste (mêmes filtres) après avoir coché un livre
        model.addAttribute("back", "/books" + (request.getQueryString() != null ? "?" + request.getQueryString() : ""));
        return "books/list";
    }

    @GetMapping("/books/{id}")
    public String detail(@PathVariable int id, Model model) {
        Book book = bookService.findBook(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Livre introuvable"));
        model.addAttribute("book", book);
        model.addAttribute("readEntry", readingService.find(id).orElse(null));
        return "books/detail";
    }

    @PostMapping("/books/{id}/read")
    public String markAsRead(@PathVariable int id, @RequestParam(required = false) String back) {
        readingService.markAsRead(id);
        return "redirect:" + safeBack(back, id);
    }

    @PostMapping("/books/{id}/unread")
    public String markAsUnread(@PathVariable int id, @RequestParam(required = false) String back) {
        readingService.markAsUnread(id);
        return "redirect:" + safeBack(back, id);
    }

    /** N'accepte qu'un chemin relatif à l'application, pour éviter les redirections ouvertes. */
    private static String safeBack(String back, int id) {
        if (back != null && back.startsWith("/") && !back.startsWith("//") && !back.contains("\\")) {
            return back;
        }
        return "/books/" + id;
    }
}
