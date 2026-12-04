# Movie recommender

A personal Java movie recommender with a desktop interface and a command line interface. Both learn genre preferences from movies you rate. The catalog is stored in CSV, and your ratings are saved separately in `data/my_ratings.csv`.

## Run the desktop interface

Requires a Java 17 or newer JDK. From PowerShell:

```powershell
cd C:\Users\samue\CSE-381\Movie_Recommender
.\run.ps1 -Gui
```

The **Recommendations** tab has optional Hours, Minutes, and US certificate limits. Leave both runtime boxes blank for any length, or enter a positive limit with 0–59 minutes. Click **Give recommendations** to show ten unwatched movies as poster cards. Each card shows a movie poster when one has been matched, plus its title, certificate, genres, and runtime in hours and minutes. Movies without a verified poster retain the placeholder.

The **Rate Movies** tab initially shows every movie you have rated, highest personal rating first. Use **Sort by your rating** to switch between highest and lowest first. Movies with equal personal ratings have a stable title order. Search the full catalog by pressing Enter or clicking the magnifying glass; clearing the search restores your rated movies. Choose a card to open its rating popup. Enter any rating from 0.0 to 5.0 and click **Save rating** to add or change it. A rated movie also has **Delete rating**, followed by a confirmation. Successful changes close the popup, update the gallery, and briefly show **Success**; a failed write leaves the popup open with an error and keeps the previous rating. Ratings whose movie is missing from the catalog remain listed by ID so you can edit or delete them. Ratings are saved in `data/my_ratings.csv`. After a change, return to Recommendations and click the button again to refresh the list.

### Movie posters

The desktop app uses [TMDB](https://www.themoviedb.org/) to find posters. [Create a TMDB API credential](https://developer.themoviedb.org/docs/getting-started), then copy the **API Read Access Token** from your TMDB account settings. Put it in a `.env` file in the project folder:

```text
TMDB_READ_ACCESS_TOKEN=your-token-here
```

Then run `.\run.ps1 -Gui` from PowerShell. You can also set the token for the current terminal instead:

```powershell
$env:TMDB_READ_ACCESS_TOKEN = 'your TMDB API Read Access Token'
.\run.ps1 -Gui
```

Keep this token private and out of the repository; `.env` is ignored by Git. A terminal environment variable takes precedence over `.env`. A card says **Loading poster** while checking for an image and **Poster unavailable** when the token is absent, a title match is uncertain, TMDB has no poster, or a download fails. A saved poster still appears without a token or internet connection. The **Credits** button shows TMDB's required attribution and setup status.

Poster lookups run in the background. The app searches by title and checks TMDB's director credits before saving a unique match in `data/poster-matches.properties`. Catalog years are not used for poster matching because many source years are incorrect. When several movies share both a title and director, the app compares genre and runtime; it accepts a match only when one candidate agrees on animation, shares a genre, and is within ten minutes of the catalog runtime. Remaining ambiguous movies keep the placeholder. Old matches made using the year rule are checked again, and their old image files are removed as new posters are cached.

The image cache is `data/poster-cache/`; it downloads only displayed movies and removes older images when its total reaches 50 MB. Both poster files and matches are ignored by Git. You can remove `data/poster-cache/` to reclaim its space; posters will download again when viewed. If a movie was matched incorrectly, remove its entry from `data/poster-matches.properties` and clear `data/poster-cache/` before restarting the app.

### Update US age ratings

Run the catalog-wide TMDB update before opening the desktop or command line app:

```powershell
.\run.ps1 -UpdateCertifications
```

After a matching improvement, retry previously unmatched movies without rechecking verified ratings:

```powershell
.\run.ps1 -UpdateCertifications -RetryUnmatched
```

The update searches by title and director even if a movie has no poster, and uses genre and runtime to resolve duplicate candidates. It checks US release certifications in this order: theatrical, limited theatrical, digital, then physical. A blank or unsupported rating is skipped; conflicting ratings at the same priority stay unresolved. The update writes `data/us_certifications.csv` in small checkpoints and resumes from that file when run again. Temporary API failures are retried on the next run. The original `data/movies.csv` remains intact.

When the app next starts, a verified US rating replaces the original certificate for display and age filtering. Movies without a verified US rating keep their original certificate and current filter behavior. TMDB reports these certifications from its release data; they are not a direct feed from the ratings board.

The TMDB logo in `assets/tmdb-logo.svg` comes from [TMDB's official logo](https://www.themoviedb.org/about/logos-attribution); `assets/tmdb-logo.png` is a [PNG rendering of the same logo](https://commons.wikimedia.org/wiki/File:Tmdb.new.logo.svg) for Swing. This product uses the TMDB API but is not endorsed or certified by TMDB.

## Run the command line interface

```powershell
.\run.ps1
```

The script compiles the source and opens a menu to find and rate movies, request ten recommendations, or view your ratings. Type part of a movie title to find it. Your ratings can be any number from 0.0 to 5.0, including decimals. An invalid rating prompts you to try again. Rating a movie again replaces your earlier rating.

When requesting recommendations, press Enter to skip either optional limit. With no age limit, movies with unknown or non-US certificates remain eligible. With a US certificate limit, only G, PG, PG-13, R, and NC-17 certificates at or below that limit are eligible. Movies already rated are excluded.

The personal score combines your genre preferences. A 3-star rating is neutral; higher ratings raise the scores of shared genres, and lower ratings reduce them. Two neutral observations smooth each genre so one rating has limited influence. Matching several genres helps more than matching one. Ties use the catalog's public IMDb rating, then vote count, title, and ID. With no personal ratings, the program shows a varied starter list of publicly well-rated movies.

## Catalog

`data/movies.csv` is a compact catalog derived from [Aman Barthwal's IMDb Movies Data on Kaggle](https://www.kaggle.com/datasets/amanbarthwal/imdb-movies-data). It retains title, source year, director, certificate, runtime, genres, public rating, and votes. Some source years are visibly inconsistent with the movie titles, so the interface displays the director instead of the year. The supplied source does not include IMDb or TMDB IDs. The preparation script assigns stable IDs based on title, year, and director; it rejects duplicate identities. If any of those three fields changes in a later source version, the movie's ID changes and its saved personal rating will need to be matched again.

To rebuild the catalog from a downloaded copy of the source CSV:

```powershell
.\prepare-catalog.ps1 -SourceCsv 'C:\path\to\imdb-movies-dataset.csv'
```

The script skips rows missing the title, genre, valid runtime, public rating, or vote count. The original certificate is retained without guessing a US equivalent. This catalog is a snapshot; it does not fetch live movie data.

## Project layout

- `src/movies`: catalog loading, personal rating storage, scoring, desktop interface, and command line interface
- `data/movies.csv`: prepared movie catalog
- `data/my_ratings.csv`: your personal ratings, ignored by Git
- `data/us_certifications.csv`: resumable TMDB US rating updates keyed by catalog movie ID
- `data/poster-cache/` and `data/poster-matches.properties`: local poster cache and matches, ignored by Git
- `tests/movies`: focused checks for CSV parsing, ranking, limits, and saved ratings
