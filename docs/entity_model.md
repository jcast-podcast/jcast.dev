# Entity Model

The site has no database: entities live as files. Episodes and blog articles are Markdown page bundles with YAML
front matter (`content/episodes/`, `content/blog/`), people are YAML files in `data/people/` (the file name is the
identifier, the slug of the person's name), topic descriptions are `data/topics.yaml`, and podcast and season data is `data/podcast.yml`. Lists in
front matter (`guests`, `authors`, `topics`, `hosts`) are modelled as join entities.

## Entity Relationship Diagram

```mermaid
erDiagram
    PODCAST ||--o{ SEASON : "has"
    PODCAST ||--o{ LISTENING_PLATFORM : "is available on"
    SEASON ||--o{ SEASON_HOST : "is hosted by"
    PERSON ||--o{ SEASON_HOST : "hosts"
    SEASON |o--o{ EPISODE : "contains"
    EPISODE ||--o{ EPISODE_GUEST : "features"
    PERSON ||--o{ EPISODE_GUEST : "appears as guest"
    BLOG_POST ||--o{ BLOG_AUTHOR : "is written by"
    PERSON |o--o{ BLOG_AUTHOR : "writes"
    EPISODE ||--o{ EPISODE_TOPIC : "is about"
    TOPIC ||--o{ EPISODE_TOPIC : "groups"
    BLOG_POST ||--o{ BLOG_POST_TOPIC : "is about"
    TOPIC ||--o{ BLOG_POST_TOPIC : "groups"
    PERSON ||--o{ SOCIAL_PROFILE : "has"
```

### PODCAST

The JCast show itself, as presented to listeners and search engines.

| Attribute   | Description                                  | Data Type | Length/Precision | Validation Rules |
|-------------|----------------------------------------------|-----------|------------------|------------------|
| name        | Name of the podcast                          | String    | -                | Primary Key      |
| description | One-sentence pitch of the podcast            | String    | -                | Not Null         |
| url         | Public address of the site                   | String    | -                | Not Null, Format: URL |
| in_language | Language and region of the content (nl-BE)   | String    | -                | Not Null         |
| image       | Logo used when a page has no image of its own | String   | -                | Not Null         |
| web_feed    | Address of the podcast feed                  | String    | -                | Optional, Format: URL |

### SEASON

A numbered season of the podcast with its fixed hosts.

| Attribute    | Description            | Data Type | Length/Precision | Validation Rules                     |
|--------------|------------------------|-----------|------------------|--------------------------------------|
| number       | Season number          | Integer   | -                | Primary Key                          |
| podcast_name | Podcast of the season  | String    | -                | Not Null, Foreign Key (PODCAST.name) |

### SEASON_HOST

A person who hosts every episode of a season.

| Attribute     | Description        | Data Type | Length/Precision | Validation Rules                           |
|---------------|--------------------|-----------|------------------|--------------------------------------------|
| season_number | The season         | Integer   | -                | Primary Key, Foreign Key (SEASON.number)   |
| person_id     | The hosting person | String    | -                | Primary Key, Foreign Key (PERSON.id)       |

### LISTENING_PLATFORM

An external app or site where the podcast can be followed.

| Attribute    | Description                                     | Data Type | Length/Precision | Validation Rules |
|--------------|-------------------------------------------------|-----------|------------------|------------------|
| key          | Platform key                                    | String    | -                | Primary Key, Values: spotify, apple, amazon, itunes, podcastaddict, deezer, playerfm |
| url          | Address of the podcast on the platform          | String    | -                | Not Null, Format: URL |
| podcast_name | Podcast listed on the platform                  | String    | -                | Not Null, Foreign Key (PODCAST.name) |

### EPISODE

One published recording, either numbered within a season or a special; its show notes are an optional companion text.

| Attribute      | Description                                                   | Data Type | Length/Precision | Validation Rules |
|----------------|---------------------------------------------------------------|-----------|------------------|------------------|
| slug           | Folder name, also the last part of the page address (`s02e07-…`) | String | -                | Primary Key      |
| season_number  | Season the episode belongs to; absent on most specials (read as 1 when absent) | Integer | - | Optional, Foreign Key (SEASON.number) |
| episode        | Episode number within the season; never 0                    | Integer   | -                | Optional, Min: 1 |
| title          | Title of the episode                                          | String    | -                | Not Null         |
| date           | Publication date                                              | Date      | -                | Not Null         |
| description    | Short description for search engines and social media         | String    | -                | Not Null         |
| body           | Episode description in Markdown                               | String    | -                | Not Null         |
| show_notes     | Show notes in Markdown, from a separate file next to the episode | String | -                | Optional         |
| thumbnail      | Thumbnail image; a legacy absolute path resolved to the bundle's thumbnail file | String | - | Not Null |
| thumbnail_alt  | Alternative text of the thumbnail                             | String    | -                | Optional         |
| social_image   | Image used for social media previews                          | String    | -                | Optional         |
| player         | Address of the embeddable player of the Podcast Host Platform | String    | -                | Not Null, Format: URL |
| transistor_id  | Identifier of the episode at the Podcast Host Platform        | String    | -                | Optional         |
| audio          | Address of the recording, for structured data                 | String    | -                | Optional, Format: URL |
| duration       | Length of the recording in seconds, for structured data       | Integer   | -                | Optional, Min: 1 |
| language       | Language of the episode when it differs from the podcast's    | String    | -                | Optional, Format: `en` or `nl-BE` |
| special        | Whether the episode is a special outside the numbering        | Boolean   | -                | Optional         |
| special_label  | Badge label of a special; defaults to "Special"               | String    | -                | Optional         |
| special_number | Order number among the specials                               | Integer   | -                | Optional, Min: 1 |
| draft          | Whether the episode is still a draft                          | Boolean   | -                | Optional         |

#### Constraints

- An episode has either `season_number` and `episode`, or `special` set to true.

### BLOG_POST

An article written by one or more crew members.

| Attribute   | Description                                              | Data Type | Length/Precision | Validation Rules |
|-------------|----------------------------------------------------------|-----------|------------------|------------------|
| slug        | Folder name, also the last part of the page address (`2026-10-26-…`) | String | -       | Primary Key      |
| title       | Title of the article                                     | String    | -                | Not Null         |
| date        | Publication date                                         | Date      | -                | Not Null         |
| summary     | Short summary shown on cards                             | String    | -                | Optional         |
| description | Description for search engines; falls back to summary    | String    | -                | Optional         |
| image       | Lead image of the article                                | String    | -                | Optional         |
| image_alt   | Alternative text of the lead image                       | String    | -                | Optional         |
| body        | Article text in Markdown                                 | String    | -                | Not Null         |
| draft       | Whether the article is still a draft                     | Boolean   | -                | Optional         |

### PERSON

A host, guest or author, kept once and referred to by identifier from episodes, articles and seasons.

| Attribute   | Description                                                     | Data Type | Length/Precision | Validation Rules |
|-------------|-----------------------------------------------------------------|-----------|------------------|------------------|
| id          | Slug of the name, also the file name `data/people/<id>.yml` (`maarten-casteels`) (UC-007 BR-013) | String | - | Primary Key, Format: lower case letters, digits and hyphens |
| name        | Full name                                                       | String    | -                | Not Null         |
| schema_id   | Stable identifier for structured data: the identifier on the person's own website, else `https://jcast.dev/#person-<id>` | String | - | Optional, Format: URL |
| url         | Personal website                                                | String    | -                | Optional, Format: URL |
| image       | Portrait, `/images/avatars/<id>-avatar` with its image extension | String   | -                | Not Null         |
| bio         | One-line bio, used for authors                                  | String    | -                | Optional         |
| about_blurb | Introduction on the about page, used for hosts                  | String    | -                | Optional         |
| description | Longer description, used for guests                             | String    | -                | Optional         |
| same_as     | Canonical identities of the person for search engines (JSON-LD `sameAs`), apart from the social links the site shows | List of String | - | Optional, Format: URL |

### SOCIAL_PROFILE

A link to a person's profile on a social network.

| Attribute | Description             | Data Type | Length/Precision | Validation Rules |
|-----------|-------------------------|-----------|------------------|------------------|
| person_id | Owner of the profile    | String    | -                | Primary Key, Foreign Key (PERSON.id) |
| platform  | Social network          | String    | -                | Primary Key, Values: linkedin, github, bluesky, instagram, youtube, mastodon, website |
| url       | Address of the profile  | String    | -                | Not Null, Format: URL |

### EPISODE_GUEST

A person who appears as guest in an episode.

| Attribute    | Description     | Data Type | Length/Precision | Validation Rules                        |
|--------------|-----------------|-----------|------------------|-----------------------------------------|
| episode_slug | The episode     | String    | -                | Primary Key, Foreign Key (EPISODE.slug) |
| person_id    | The guest       | String    | -                | Primary Key, Foreign Key (PERSON.id)    |

### BLOG_AUTHOR

An author of an article, either a known person or, for older articles, a bare name.

| Attribute      | Description                                   | Data Type | Length/Precision | Validation Rules                          |
|----------------|-----------------------------------------------|-----------|------------------|-------------------------------------------|
| blog_post_slug | The article                                   | String    | -                | Primary Key, Foreign Key (BLOG_POST.slug) |
| position       | Order of the author on the article            | Integer   | -                | Primary Key, Min: 1                       |
| person_id      | The author's profile                          | String    | -                | Optional, Foreign Key (PERSON.id)         |
| name           | Author name when no profile is referenced     | String    | -                | Optional                                  |

### TOPIC

A subject that groups episodes and articles.

| Attribute   | Description                                              | Data Type | Length/Precision | Validation Rules |
|-------------|----------------------------------------------------------|-----------|------------------|------------------|
| key         | Lowercase, hyphenated name used in the address (`clean-code`) | String | -                | Primary Key      |
| name        | Display name as written on content (`Clean Code`)        | String    | -                | Not Null         |
| description | One-sentence description of the topic                    | String    | -                | Optional         |

### EPISODE_TOPIC

A topic an episode is about; the first three count for cards and related content.

| Attribute    | Description                      | Data Type | Length/Precision | Validation Rules                        |
|--------------|----------------------------------|-----------|------------------|-----------------------------------------|
| episode_slug | The episode                      | String    | -                | Primary Key, Foreign Key (EPISODE.slug) |
| topic_key    | The topic                        | String    | -                | Primary Key, Foreign Key (TOPIC.key)    |
| position     | Order of the topic on the episode | Integer  | -                | Not Null, Min: 1                        |

### BLOG_POST_TOPIC

A topic an article is about; the first three count for cards and related content.

| Attribute      | Description                       | Data Type | Length/Precision | Validation Rules                          |
|----------------|-----------------------------------|-----------|------------------|-------------------------------------------|
| blog_post_slug | The article                       | String    | -                | Primary Key, Foreign Key (BLOG_POST.slug) |
| topic_key      | The topic                         | String    | -                | Primary Key, Foreign Key (TOPIC.key)      |
| position       | Order of the topic on the article | Integer   | -                | Not Null, Min: 1                          |
