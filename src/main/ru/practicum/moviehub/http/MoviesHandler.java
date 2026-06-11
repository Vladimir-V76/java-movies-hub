package ru.practicum.moviehub.http;

import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import com.sun.net.httpserver.HttpExchange;
import ru.practicum.moviehub.api.ApiResult;
import ru.practicum.moviehub.api.ErrorResponse;
import ru.practicum.moviehub.model.Movie;
import ru.practicum.moviehub.store.MoviesStore;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Year;
import java.util.Optional;

public class MoviesHandler extends BaseHttpHandler {
    MoviesStore moviesStore;
    Gson gson = new Gson();

    record NewMovie(String title, int year) {
    }

    public MoviesHandler(MoviesStore moviesStore) {
        this.moviesStore = moviesStore;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        ApiResult result;
        switch (method) {
            case "GET":
                result = handleGetRequest(exchange);
                BaseHttpHandler.sendJson(exchange, result.getCode(), result.getResponse());
                break;
            case "POST":
                result = handlePostRequest(exchange);
                BaseHttpHandler.sendJson(exchange, result.getCode(), result.getResponse());
                break;
            case "DELETE":
                result = handleDeleteRequest(exchange);
                if (result.getCode() == 204) {
                    BaseHttpHandler.sendNoContent(exchange);
                } else {
                    BaseHttpHandler.sendJson(exchange, result.getCode(), result.getResponse());
                }
                break;
            default:
                BaseHttpHandler.sendJson(exchange, 405, "Method Not Allowed");
        }

    }

    private ApiResult handleGetRequest(HttpExchange exchange) {
        String requestPath = exchange.getRequestURI().getPath();
        int id;
        int year;
        String stringParam = exchange.getRequestURI().getQuery();
        if (requestPath.equals("/movies") && stringParam == null) {
            String response = gson.toJson(moviesStore.getListMovies());
            return new ApiResult(200, response);
        }
        if (requestPath.startsWith("/movies/")) {
            String stringId = requestPath.substring("/movies/".length());
            if (stringId.isBlank()) {
                return new ApiResult(400, "Не указан ID");
            }
            try {
                id = Integer.parseInt(stringId);
            } catch (NumberFormatException e) {
                return new ApiResult(400, "Некорректный ID");
            }

            Movie movie = moviesStore.searchMovieById(id);
            if (movie == null) {
                return new ApiResult(404, "Фильм не найден");
            } else {
                return new ApiResult(200, gson.toJson(movie));
            }

        }
        if (!(stringParam == null)) {
            if (stringParam.startsWith("year=")) {
                String[] params = stringParam.split("=", 2);
                if (params.length != 2) {
                    return new ApiResult(400, "Некорректный параметр запроса - 'year'");
                }
                try {
                    year = Integer.parseInt(params[1]);
                } catch (NumberFormatException e) {
                    return new ApiResult(400, "Некорректный параметр запроса - 'year'");
                }
                return new ApiResult(200, gson.toJson(moviesStore.searchMovieByYear(year)));
            } else {
                return new ApiResult(400, "Некорректный параметр запроса - 'year'");
            }
        }
        return new ApiResult(404, "Некорректный путь");
    }

    private ApiResult handlePostRequest(HttpExchange exchange) {
        ErrorResponse errors = new ErrorResponse();
        String body;
        try (InputStream inputStream = exchange.getRequestBody()) {
            body = new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            errors.setError("Внутренняя ошибка");
            errors.setDetails("Не удалось прочитать текст запроса");
            return new ApiResult(500, gson.toJson(errors));
        }
        if (body.isBlank()) {
            errors.setError("Ошибка валидации");
            errors.setDetails("Тело запроса не должно быть пустым");
            return new ApiResult(422, gson.toJson(errors));
        }
        if (exchange.getRequestHeaders().get("Content-Type") == null) {
            return new ApiResult(415, "Заголовок Content-Type обязателен для этого запроса");
        }
        Optional<String> result = exchange.getRequestHeaders().get("Content-Type").stream()
                .map(s -> s.trim().toLowerCase())
                .filter(s -> s.contains("application/json"))
                .findFirst();
        if (result.isEmpty()) {
            return new ApiResult(415, "Unprocessable Entity");
        }

        NewMovie newMovie;
        try {
            newMovie = gson.fromJson(body, NewMovie.class);
        } catch (JsonSyntaxException e) {
            return new ApiResult(400, "Не корректный JSON");
        }

        String title = newMovie.title();
        if (title == null) {
            errors.setError("Ошибка валидации");
            errors.setDetails("Название не должно быть null");
            return new ApiResult(422, gson.toJson(errors));
        }
        if (title.isBlank()) {
            errors.setError("Ошибка валидации");
            errors.setDetails("Название не должно быть пустым");
        }
        if (title.length() > 100) {
            errors.setError("Ошибка валидации");
            errors.setDetails("Слишком длинное название. Должно быть не более 100 символов");
        }
        int year = newMovie.year();
        if (year < 1888 || year > Year.now().getValue() + 1) {
            errors.setError("Ошибка валидации");
            errors.setDetails("Год должен быть между 1888 и 2027");
        }

        if (!errors.getDetails().isEmpty()) {
            return new ApiResult(422, gson.toJson(errors));
        }

        Movie responseMovie = new Movie(title, newMovie.year());
        if (moviesStore.addMovie(responseMovie)) {
            return new ApiResult(201, gson.toJson(responseMovie));
        } else {
            errors.setError("Ошибка валидации");
            errors.setDetails("Такой фильм уже есть в коллекции");
            return new ApiResult(409, gson.toJson(errors));
        }
    }

    private ApiResult handleDeleteRequest(HttpExchange exchange) {
        String requestPath = exchange.getRequestURI().getPath();
        int id;
        if (requestPath.startsWith("/movies/")) {
            String stringId = requestPath.substring("/movies/".length());
            if (stringId.isBlank()) {
                return new ApiResult(400, "Не указан ID");
            }
            try {
                id = Integer.parseInt(stringId);
            } catch (NumberFormatException e) {
                return new ApiResult(400, "Некорректный ID");
            }

            boolean isMovieDeleted = moviesStore.removeMovie(id);
            if (isMovieDeleted) {
                return new ApiResult(204, gson.toJson("Фильм удален"));
            } else {
                return new ApiResult(404, "Фильм не найден");
            }
        }
        return new ApiResult(404, "Некорректный путь");
    }
}
