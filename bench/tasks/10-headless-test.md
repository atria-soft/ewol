# Task 10: test a screen without a display

The sign-up screen of an application is given: `bench.Signup`, with `public static Window window()`. It is already on the
classpath of `run.sh`; you write **its test**, not the screen. The test drives the screen as a user does, in a window
without a display, with the test tools of the ewol toolkit, and checks the behaviour below.

## What you write

One JUnit 5 test class `bench.Task10Test`, file `src/bench/Task10Test.java` of your work dir, with as many `@Test`
methods as you need (JUnit 5 is on the classpath: `org.junit.jupiter.api.Test`, `org.junit.jupiter.api.Assertions`).
It shows the screen (it does not start an application), clicks and types, and asserts what the screen should do.

`run.sh 10 <your work dir>` then checks three things: your test compiles and **passes on the correct screen**, and it
**fails on each of three broken versions of the screen** (each differs from the correct one by one rule below that it gets
wrong). A test that asserts too little lets a broken version through; a test that asserts something the screen does
not do fails on the correct one. The broken versions are not shown: read the rules and test each one, at its limits.

## The screen and its rules

A form of four rows, each with a caption on its left, then a button on the right, and a status line (empty at the start):

1. **Username**: a text field (id `username`).
2. **Password**: a password field (id `password`).
3. **Confirm**: a password field (id `confirm`).
4. A check box captioned `I accept the terms` (id `terms`), unchecked at the start.

The button reads `Create account`. The status line has the id `status`. The rules:

- The username is valid with 3 characters or more.
- The password is valid with 8 characters or more. A non-empty password shorter than that shows the message
  `At least 8 characters` under the password field. The message disappears as soon as the password is long enough.
- The confirmation must be equal to the password (every character, upper and lower case matter). A non-empty
  confirmation that differs from the password shows `Passwords do not match` under the confirm field, and the message
  disappears as soon as they are equal.
- The button is disabled until the username is valid, the password is valid, the confirmation equals the password and
  the terms are accepted. It is disabled again as soon as one of them stops being true.
- A click on the button writes `Account created for <username>` in the status line (the username as typed); the status
  line is emptied at the next edit.

## Done when

`bench/run.sh 10 <your work dir>` prints PASS: your tests pass on the correct screen and make each broken version
fail. The test must not depend on the order of its methods, nor on the time.
