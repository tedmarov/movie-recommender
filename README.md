# Movie Recommender

A Java 17 movie recommender implementation using MovieLens data. The project
uses Gradle Kotlin DSL and JUnit 5.

Implementation code is under `src/main/java/app/recommender` and tests are
under `src/test/java/app/recommender`. Average rankings, user similarities, and
weighted movie rankings are available.

## Requirements

- Java 17
- Gradle 8.10 or newer

## Build and test

```bash
gradle test
```

Run with the MovieLens files, user ID, neighbor count, and result limit:

```bash
gradle run --args="movies.csv ratings.csv 1 5 5"
```

For the local web interface:

```bash
gradle runWeb --args="movies.csv ratings.csv"
```

Open `http://127.0.0.1:8080/`. Other users on the same machine can access it.
Choose "Rate movies yourself" to rate up to 20 popular movies. Ratings are used
only for that request and are not saved by the server.

## Data

Use the UTF-8 `movies.csv` and `ratings.csv` files from the
[MovieLens latest-small dataset](https://grouplens.org/datasets/movielens/latest/).
Provide their paths to `MovieLensCsv.read(moviesPath, ratingsPath)`, or use
`readMovies` and `readRatings` separately. The readers expect the standard
MovieLens headers and return immutable lists. A missing-genre sentinel or empty
genre field becomes an empty list. Malformed input raises an `IOException`
identifying the file and record or line. The aggregate does not validate
duplicate records or cross-file references.

Check the dataset's license before using or redistributing it.

## Average ratings

`MovieRanker.rank(data)` ranks all movies by average rating, highest first.
Unrated movies have an average of `0.0`. For equal averages, titles sort using
Java's natural string order, followed by movie ID for identical titles.
`MovieRanker.rank(data, minimumRatings)` includes only movies with at least
that many rating records; the minimum must be nonnegative. Results include each
movie, its average, and its rating count.

Only the most recent rating for each user and movie counts. Identical records
at the latest timestamp count once; conflicting ratings at that timestamp cause
an `IllegalArgumentException`. The original CSV records remain unchanged in
`MovieLens`. A rating referring to an unknown movie or a duplicate movie ID
also causes an `IllegalArgumentException`. Rankings are calculated in memory
and returned as an immutable list.

## User similarities

`UserSimilarities.calculate(data, userId)` computes dot products of the users'
most recent ratings for movies both have rated. Results exclude the target user
and include other users with no ratings in common at a score of zero. They sort
by score descending, then numeric user ID ascending. An unknown user ID causes
an `IllegalArgumentException`; only users represented by ratings are known.
These are raw, positive MovieLens ratings, not centered preference scores.

## Weighted movie rankings

`MovieRecommendations.rank(data, userId, neighborCount)` uses up to the
requested number of most similar users. The count must be positive, and at
least one other user must exist. For each movie, it averages the nonzero
products of neighbor similarity and rating; without contributors, its score is
`0.0`. These scores are not 0–5 rating predictions. The result includes rated
and unrated movies, sorted by score descending, then title and movie ID.
`MovieRecommendations.group(data, userId, neighborCount, limit)` separates
rated and unrated movies, returning up to the positive limit in each group.

`MovieRecommendations.recommendForRatings(data, ratings, neighborCount, limit)`
accepts a map of MovieLens movie IDs to personal ratings. It returns unseen
movies with support from similar users and does not change or save the ratings.
It reports an error when the supplied ratings have no overlap with MovieLens.

