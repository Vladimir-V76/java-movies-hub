package ru.practicum.moviehub.http;

import com.google.gson.*;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.practicum.moviehub.api.ErrorResponse;
import ru.practicum.moviehub.model.Movie;
import ru.practicum.moviehub.store.MoviesStore;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class MoviesApiTest {
    private static final String BASE = "http://localhost:8080"; // !!! добавьте базовую часть URL
    private static MoviesServer server;
    private static HttpClient client;
    private static final MoviesStore moviesStore = new MoviesStore();
    private static Gson gson;

    record NewMovie(String title, int year) {
    }

    @BeforeAll
    static void beforeAll() {
        server = new MoviesServer(moviesStore, 8080);
        gson = new Gson();
        client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .build();
        server.start();
    }

    @BeforeEach
    void beforeEach() {
        moviesStore.clearListMovies();
    }

    @AfterAll
    static void afterAll() {
        if (server != null) {
            server.stop();
        }
    }

    @Test
    void getMovies_whenEmpty_returnsEmptyArray() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies")) // !!! Добавьте правильный URI
                .header("Content-Type", "application/json; charset=UTF-8")
                .GET()
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(200, resp.statusCode(), "GET /movies должен вернуть 200");

        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");
        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");

        String body = resp.body().trim();
        assertTrue(body.startsWith("[") && body.endsWith("]"),
                "Ожидается JSON-массив");
    }

    @Test
    void getMovies_whenFull_ReturnsFullArray() throws Exception {
        moviesStore.addMovie(new Movie("Test1", 2020));
        moviesStore.addMovie(new Movie("Test2", 2018));
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies")) // !!! Добавьте правильный URI
                .header("Content-Type", "application/json; charset=UTF-8")
                .GET()
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(200, resp.statusCode(), "GET /movies должен вернуть 200");

        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");
        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");

        String body = resp.body().trim();
        List<Movie> listMovie = gson.fromJson(body, new ListOfMoviesTypeToken().getType());
        assertEquals(2, listMovie.size(), "Ожидается JSON-массив");
    }

    @Test
    void postMovies_ReturnMovieIfMovieIsAdd() throws Exception {
        NewMovie testMovie = new NewMovie("Test1", 1996);
        String requestBody = gson.toJson(testMovie);
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", "application/json; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(201, resp.statusCode(), "POST /movies должен вернуть 201");
        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");
        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");

        String body = resp.body().trim();
        Movie responseMovie = gson.fromJson(body, Movie.class);
        assertTrue(responseMovie.getTitle().equals("Test1")
                && responseMovie.getYear() == 1996 && responseMovie.getId() > 0);
    }

    @Test
    void postMovies_ReturnErrorIfTitleIsEmpty() throws Exception {
        NewMovie testMovie = new NewMovie("", 1996);
        String requestBody = gson.toJson(testMovie);
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", "application/json; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(422, resp.statusCode(), "POST /movies должен вернуть 422");

        String body = resp.body().trim();
        ErrorResponse response = gson.fromJson(body, ErrorResponse.class);
        assertTrue(response.getError().equals("Ошибка валидации")
                && response.getDetails().contains("Название не должно быть пустым"));
    }

    @Test
    void postMovies_returnErrorIfTitleLongerThan100Characters() throws Exception {
        StringBuilder title = new StringBuilder();
        for (int i = 10; i <= 60; i++) {
            title.append(i);
        }
        NewMovie testMovie = new NewMovie(String.valueOf(title), 1996);
        String requestBody = gson.toJson(testMovie);
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", "application/json; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(422, resp.statusCode(), "POST /movies должен вернуть 422");

        String body = resp.body().trim();
        ErrorResponse response = gson.fromJson(body, ErrorResponse.class);
        assertTrue(response.getError().equals("Ошибка валидации")
                && response.getDetails().contains("Слишком длинное название. Должно быть не более 100 символов"));
    }

    @Test
    void postMovies_returnErrorIfYearLessThan1888() throws Exception {
        NewMovie testMovie = new NewMovie("Test1", 1887);
        String requestBody = gson.toJson(testMovie);
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", "application/json; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(422, resp.statusCode(), "POST /movies должен вернуть 422");

        String body = resp.body().trim();
        ErrorResponse response = gson.fromJson(body, ErrorResponse.class);
        assertTrue(response.getError().equals("Ошибка валидации")
                && response.getDetails().contains("Год должен быть между 1888 и 2027"));
    }

    @Test
    void postMovies_returnErrorIfYearMoreThanCurrentYearPlus1() throws Exception {
        NewMovie testMovie = new NewMovie("Test1", 2028);
        String requestBody = gson.toJson(testMovie);
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", "application/json; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(422, resp.statusCode(), "POST /movies должен вернуть 422");

        String body = resp.body().trim();
        ErrorResponse response = gson.fromJson(body, ErrorResponse.class);
        assertTrue(response.getError().equals("Ошибка валидации")
                && response.getDetails().contains("Год должен быть между 1888 и 2027"));
    }

    @Test
    void postMovies_returnErrorIfIncorrectContent_Type() throws Exception {
        NewMovie testMovie = new NewMovie("Test1", 1954);
        String requestBody = gson.toJson(testMovie);
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", "text/plain; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(415, resp.statusCode(), "POST /movies должен вернуть 415");
    }

    @Test
    void postMovies_returnErrorIfIncorrectJson() throws Exception {
        String requestBody = gson.toJson("\"title\":\"Test\",\"year\"1987");
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", "application/json; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(400, resp.statusCode(), "POST /movies должен вернуть 400");
    }

    @Test
    void getMoviesId_returnMovieOnCorrectId() throws Exception {
        moviesStore.addMovie(new Movie("Test1", 2000));
        moviesStore.addMovie(new Movie("Test2", 2001));
        moviesStore.addMovie(new Movie("Test3", 2002));
        moviesStore.addMovie(new Movie("Test4", 2003));

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies/3"))
                .header("Content-Type", "application/json; charset=UTF-8")
                .GET()
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(200, resp.statusCode(), "POST /movies должен вернуть 200");
        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");
        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");
        Movie movie = gson.fromJson(resp.body().trim(), Movie.class);
        assertEquals(3, movie.getId(), "ID должен быть равен 3");
        assertEquals("Test3", movie.getTitle(), "Title должен быть равен Test3");
    }

    @Test
    void getMoviesId_return404IfMovieNotFoundFromId() throws Exception {
        moviesStore.addMovie(new Movie("Test1", 2000));
        moviesStore.addMovie(new Movie("Test2", 2001));
        moviesStore.addMovie(new Movie("Test3", 2002));

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies/5"))
                .header("Content-Type", "application/json; charset=UTF-8")
                .GET()
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(404, resp.statusCode(), "POST /movies должен вернуть 404");
        assertEquals("Фильм не найден", resp.body().trim(), "Должно быть \"Фильм не найден\"");
    }

    @Test
    void getMoviesId_return400IfIdIsIncorrect() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies/s5"))
                .header("Content-Type", "application/json; charset=UTF-8")
                .GET()
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(400, resp.statusCode(), "POST /movies должен вернуть 400");
        assertEquals("Некорректный ID", resp.body().trim(), "Должно быть \"Некорректный ID\"");
    }

    @Test
    void deleteMoviesId_return204IfMovieDeletedFromID() throws Exception {
        moviesStore.addMovie(new Movie("Test1", 2000));
        moviesStore.addMovie(new Movie("Test2", 2001));
        moviesStore.addMovie(new Movie("Test3", 2002));
        moviesStore.addMovie(new Movie("Test4", 2003));

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies/2"))
                .header("Content-Type", "application/json; charset=UTF-8")
                .DELETE()
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(204, resp.statusCode(), "POST /movies должен вернуть 204");
        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");
        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");
    }

    @Test
    void deleteMoviesId_return404IfMovieNotFoundFromID() throws Exception {
        moviesStore.addMovie(new Movie("Test1", 2000));
        moviesStore.addMovie(new Movie("Test2", 2001));
        moviesStore.addMovie(new Movie("Test3", 2002));
        moviesStore.addMovie(new Movie("Test4", 2003));

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies/5"))
                .header("Content-Type", "application/json; charset=UTF-8")
                .DELETE()
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(404, resp.statusCode(), "POST /movies должен вернуть 404");
    }

    @Test
    void deleteMoviesId_return400IfIdIsIncorrect() throws Exception {

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies/s5"))
                .header("Content-Type", "application/json; charset=UTF-8")
                .DELETE()
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(400, resp.statusCode(), "POST /movies должен вернуть 404");
    }

    @Test
    void getMoviesYear_returnEmptyListMoviesIfYearMovieNoInMoviesStore() throws Exception {
        moviesStore.addMovie(new Movie("Test1", 2018));
        moviesStore.addMovie(new Movie("Test2", 2018));
        moviesStore.addMovie(new Movie("Test3", 2020));
        moviesStore.addMovie(new Movie("Test4", 2021));

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies?year=2019"))
                .GET()
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(200, resp.statusCode(), "GET /movies должен вернуть 200");

        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");
        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");

        String body = resp.body().trim();
        assertTrue(body.startsWith("[") && body.endsWith("]"),
                "Ожидается JSON-массив");
    }

    @Test
    void getMoviesYear_returnListMoviesIfYearMovieInMoviesStore() throws Exception {
        moviesStore.addMovie(new Movie("Test1", 2018));
        moviesStore.addMovie(new Movie("Test2", 2018));
        moviesStore.addMovie(new Movie("Test3", 2020));
        moviesStore.addMovie(new Movie("Test4", 2021));

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies?year=2018")) // !!! Добавьте правильный URI
                .GET()
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(200, resp.statusCode(), "GET /movies должен вернуть 200");

        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");
        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");

        String body = resp.body().trim();
        List<Movie> listMovie = gson.fromJson(body, new ListOfMoviesTypeToken().getType());
        assertEquals(2, listMovie.size(), "Ожидается JSON-массив");
    }

    @Test
    void getMoviesYear_Return400IfYearNotNumber() throws Exception {

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies?year=s2018"))
                .header("Content-Type", "application/json; charset=UTF-8")
                .GET()
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(400, resp.statusCode(), "POST /movies должен вернуть 400");
        assertEquals("Некорректный параметр запроса - 'year'", resp.body().trim(),
                "Некорректный параметр запроса - 'year'");
    }

    @Test
    void should405IfMethodNotAllowed() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies?year=s2018"))
                .header("Content-Type", "application/json; charset=UTF-8")
                .PUT(HttpRequest.BodyPublishers.ofString("", StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(405, resp.statusCode(), "При отсутствии метода должен вернуть 400");
    }
}