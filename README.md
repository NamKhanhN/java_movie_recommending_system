# Movie Recommender

A desktop movie recommender built with plain Java and Swing. Like or dislike films you've seen, and it suggests others and tells you why.

![The app, with rated movies on the left and recommendations on the right](docs/screenshot.png)

## Run it

You need a Java JDK, version 21 or newer. There is nothing else to install.

**Windows:** double-click `run.bat`.

**macOS and Linux:**

```sh
javac -encoding UTF-8 -d out src/movierec/*.java
java -cp out:resources movierec.App
```

Select a movie and press **L** to like it, **D** to dislike it, or **Delete** to clear the rating. Search covers titles, years, directors, genres and keywords.

Your ratings are saved in `.movie-recommender/ratings.txt` in your home folder. The app works offline.

## How it recommends

1. Each movie is described by its directors, genres and keywords. Rarer features count for more (TF-IDF), and genres get some extra weight.
2. Your likes are added up into a taste profile. Dislikes are subtracted at half strength.
3. Unrated movies that share a genre with something you liked are ranked by how closely they match the profile (cosine similarity).
4. Movies very similar to ones already on the list are moved down a little, to keep the list varied.

It compares the movies themselves and doesn't use ratings from other people.

## Add movies

Add a line to `resources/movies.txt`:

```
title | year | director(s) | genres | keywords
```

Separate multiple directors, genres or keywords with semicolons. Reuse existing keywords where you can, because a keyword only helps when at least two movies share it.

## Run the tests

On Windows, use `;` instead of `:` in the second command.

```sh
javac -encoding UTF-8 -d out src/movierec/*.java test/movierec/*.java
java -cp out:resources movierec.Tests
```
