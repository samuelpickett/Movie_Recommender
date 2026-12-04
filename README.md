# Movie Recommender

A personal Java application that recommends movies you have not rated yet. It learns your genre preferences from your 0–5 star ratings; ties use the catalog's public IMDb rating, then vote count. A desktop interface and a command line interface share a CSV movie catalog and your saved ratings. The catalog comes from the IMDb Movies Dataset linked below.

## Instructions for Build and Use

Steps to build and/or run the software:

1. Install a Java 17 or newer JDK and PowerShell, then open PowerShell in the `Movie_Recommender` folder.
2. To download posters or refresh US age ratings, add your TMDB API Read Access Token to a `.env` file in this folder. This step is optional for running the app.
3. Run `.\run.ps1 -Gui`. The script compiles the Java source and opens the desktop interface.

The optional `.env` file contains:

```text
TMDB_READ_ACCESS_TOKEN=your-token-here
```

Keep the token private; `.env` is ignored by Git. A `TMDB_READ_ACCESS_TOKEN` environment variable takes precedence over the file. Saved posters remain available offline, and the app shows **Poster unavailable** when it cannot load an image. Poster files are downloaded as needed and kept in a cache capped at 50 MB.

Other commands from the project folder:

```powershell
.\run.ps1                                              # Command line interface
.\run.ps1 -UpdateCertifications                        # Check catalog movies for US ratings
.\run.ps1 -UpdateCertifications -RetryUnmatched        # Recheck previously unmatched movies
```

The included `data/movies.csv` is ready to use. To rebuild it from a downloaded copy of the Kaggle dataset, run `.\prepare-catalog.ps1 -SourceCsv 'C:\path\to\imdb-movies-dataset.csv'`. Rebuilding can change movie IDs when a title, year, or director changes; saved personal ratings are linked to those IDs.

Instructions for using the software:

1. On **Recommendations**, optionally set a maximum runtime and US age rating, then select **Give recommendations**. The app shows up to ten movies you have not rated. Leave both runtime boxes blank for any length; the minutes box accepts 0–59. An age limit includes only movies labeled G, PG, PG-13, R, or NC-17 at or below that limit.
2. On **Rate movies**, a blank search shows your rated movies. Sort them by your rating, or search the catalog by pressing Enter or selecting the magnifying glass. Select a movie card to add or change a rating from 0 to 5, including decimals. To remove a saved rating, select **Delete rating** and confirm.
3. After changing a rating, return to **Recommendations** and select **Give recommendations** again to refresh the list. A successful save or deletion closes the popup and briefly shows **Success**; a failed write leaves the popup open with an error. The command line interface offers the same basic search, rating, and recommendation actions through a menu.

Personal ratings are stored in `data/my_ratings.csv` and ignored by Git. Verified US ratings are stored separately in `data/us_certifications.csv`; they replace the catalog certificate for display and age filtering. If no verified US rating is available, the original certificate remains. Some catalog years are inaccurate, so poster matching relies on title and director, then genre and runtime when more than one candidate remains. Uncertain matches retain the poster placeholder.

## Development Environment

To recreate the development environment, you need the following software and/or libraries with the specified versions:

* Java Development Kit 21.0.10 was used for development. The scripts compile for Java 17, so a JDK version 17 or newer is required.
* PowerShell 7.6.9 was used to run the build and catalog scripts.
* Java Swing is included with the JDK; no third-party Java libraries are required.
* TMDB API v3 and a Read Access Token are optional for downloading posters and updating US ratings.

## Useful Websites to Learn More

I found these websites useful in developing this software:

* [IMDb Movies Dataset on Kaggle](https://www.kaggle.com/datasets/amanbarthwal/imdb-movies-data)
* [TMDB API Getting Started](https://developer.themoviedb.org/docs/getting-started)
* [Java 17 Swing API documentation](https://docs.oracle.com/en/java/javase/17/docs/api/java.desktop/javax/swing/package-summary.html)
* [MPA Film Ratings search](https://www.filmratings.com/)

This product uses the TMDB API but is not endorsed or certified by TMDB. The app's **Credits** button shows its attribution. The TMDB logo assets come from [TMDB's logo page](https://www.themoviedb.org/about/logos-attribution) and a [PNG rendering on Wikimedia Commons](https://commons.wikimedia.org/wiki/File:Tmdb.new.logo.svg).

## Future Work

The following items I plan to fix, improve, and/or add to this project in the future:

* [ ] Improve the movie matching algorithm to get more posters and updated ratings
* [ ] Find a way to add more movies to the database 
* [ ] Update it to allow more than one user
