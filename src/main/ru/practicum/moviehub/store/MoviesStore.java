package ru.practicum.moviehub.store;


import ru.practicum.moviehub.model.Movie;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class MoviesStore {
    private final List<Movie> listMovies = new ArrayList<>();

    public List<Movie> getListMovies() {
        return listMovies;
    }

    public boolean addMovie(Movie movie) {
        Optional<Movie> n = listMovies.stream()
                .filter(m -> m.equals(movie))
                .findFirst();
        if (n.isPresent()) {
            return false;
        } else {
            return listMovies.add(movie);
        }
    }

    public Movie searchMovieById(int id) {
        Optional<Movie> movie = listMovies.stream()
                .filter(m -> m.getId() == id)
                .findFirst();
        return movie.orElse(null);
    }

    public List<Movie> searchMovieByYear(int year) {
        return listMovies.stream()
                .filter(m -> m.getYear() == year)
                .toList();
    }

    public boolean removeMovie(int id) {
        Optional<Movie> n = listMovies.stream()
                .filter(m -> m.getId() == id)
                .findFirst();
        if (n.isPresent()) {
            listMovies.remove(n.get());
            return true;
        } else {
            return false;
        }
    }

    public void clearListMovies() {
        listMovies.clear();
        Movie.resetCounter();
    }
}