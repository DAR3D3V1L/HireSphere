<h1 align="center">
  <img src="src/main/resources/static/assets/logo.svg" width="280" alt="HireSphere">
</h1>

Search jobs by title, company, or location, then follow a listing from the recruiter's first post to a candidate's application. HireSphere is a server-rendered job portal built with Java 21, Spring Boot 3, Thymeleaf, and MySQL.

![Illustrated mountain range from the HireSphere landing page](src/main/resources/static/assets/range.svg)

[Quick start](#quick-start) · [Try both roles](#try-both-roles) · [Resume extraction](#optional-resume-extraction) · [Tests](#tests) · [Troubleshooting](#troubleshooting)

| Who | What you can do |
| --- | --- |
| Visitor | Browse jobs and combine a keyword with a location. |
| Job seeker | Edit your profile, add skills, save jobs, and apply to openings. |
| Recruiter | Post and edit openings, review application counts, and view candidate profiles. |

## Quick start

Use **JDK 21**, **Maven 3.8.7 or newer**, and a running **MySQL 8** server. The commands below use Bash on Linux, macOS, or WSL.

~~~bash
git clone https://github.com/DAR3D3V1L/HireSphere.git
cd HireSphere
mvn -v
~~~

Check that Maven reports Java 21. You can run [the tests](#tests) immediately without installing MySQL or providing an API key.

### 1. Prepare MySQL

**Already have a jobportal database?** Keep it and skip to step 2. Hibernate updates the schema at startup. Back up valuable data before upgrading.

For a fresh installation, open MySQL as an administrator. Replace the password placeholder below with a unique local password. These statements create the database and the two registration choices. Hibernate creates the remaining tables.

~~~sql
CREATE DATABASE jobportal CHARACTER SET utf8mb4;
CREATE USER 'jobportal'@'localhost' IDENTIFIED BY 'replace-with-your-local-password';
GRANT ALL PRIVILEGES ON jobportal.* TO 'jobportal'@'localhost';

USE jobportal;
CREATE TABLE users_type (
    user_type_id INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_type_name VARCHAR(255)
);
INSERT INTO users_type (user_type_id, user_type_name)
VALUES (1, 'Recruiter'), (2, 'Job Seeker');
~~~

> [!WARNING]
> The legacy scripts in [DB_Scripts](DB_Scripts) are unnecessary for this setup. `01-jobportal.sql` drops the existing database, and `00-create-user.sql` grants server-wide privileges.

### 2. Configure and start

In the project directory, enter the database password at the prompt. The password stays out of shell history.

~~~bash
read -rsp "MySQL password: " SPRING_DATASOURCE_PASSWORD
echo
export SPRING_DATASOURCE_PASSWORD
mvn spring-boot:run
~~~

Open **[localhost:8080](http://localhost:8080/)**. Press Ctrl+C to stop the server. Repeat the password prompt in each new terminal session.

| Environment variable | Default or purpose |
| --- | --- |
| `SPRING_DATASOURCE_PASSWORD` | Required for the local MySQL account |
| `SPRING_DATASOURCE_USERNAME` | `jobportal` |
| `SPRING_DATASOURCE_URL` | `jdbc:mysql://localhost:3306/jobportal` |
| `SERVER_PORT` | `8080` |
| `OPENAI_API_KEY` | Optional, used for PDF skill extraction |
| `OPENAI_MODEL` | `gpt-4o-mini` |

## Try both roles

A fresh database starts with no listings. Use two browser profiles to try the complete workflow.

1. [Register](http://localhost:8080/register) as a **Recruiter** and [log in](http://localhost:8080/login). Post a job with a distinctive title and city.
2. In a private window, [search for the listing](http://localhost:8080/global-search/). Register as a **Job Seeker** with a different email address.
3. Complete your profile, find the listing, save it, and apply.
4. Return to the recruiter’s [dashboard](http://localhost:8080/dashboard/) and open the listing to review applicants.

## Optional resume extraction

Job seekers can enter skills manually. To try automated extraction, set `OPENAI_API_KEY` in the server environment before startup. Go to **Edit Profile → Extract skills from a PDF with OpenAI**.

The extraction form stores the uploaded PDF under `photos/jobseeker/`, replaces the previous extraction file, and queues a background task. The worker sends extracted resume text to the configured OpenAI endpoint. Only upload documents you have permission to share. API usage may incur charges. Keep credentials and user uploads out of version control.

## Tests

~~~bash
mvn test
~~~

The Spring Boot integration suite uses MockMvc and an isolated H2 database in MySQL compatibility mode. It checks public page rendering, matching and empty searches, duplicate registration, login, and dashboard access for both roles. It does not exercise live MySQL or the OpenAI API.

## Project guide

| Path | Contents |
| --- | --- |
| [Java application](src/main/java/com/jobportal) | MVC controllers, Spring Security, services, JPA entities, and repositories |
| [Resume processing](src/main/java/com/jobportal/ai) | PDF parsing, task queue, background worker, and OpenAI client |
| [Templates](src/main/resources/templates) | Thymeleaf pages for visitors, job seekers, and recruiters |
| [UI assets](src/main/resources/static) | Stylesheets, illustrations, and browser scripts |
| [Configuration](src/main/resources/application.properties) | Local runtime defaults and environment overrides |
| [Integration tests](src/test/java/com/jobportal/JobPortalApplicationTests.java) | Request and authentication tests |

## Troubleshooting

| Symptom | What to check |
| --- | --- |
| MySQL reports access denied | Run `mysql -u jobportal -p -h localhost jobportal` and verify the same password is exported in the terminal running Maven. |
| Account type dropdown is empty | Run `SELECT * FROM jobportal.users_type;` and add any missing roles from step 1. |
| Port 8080 is busy | Run `SERVER_PORT=8081 mvn spring-boot:run` and open [localhost:8081](http://localhost:8081/). |
| No listings appear | Create a recruiter account and post the first job. Clear the location and keyword filters. |
