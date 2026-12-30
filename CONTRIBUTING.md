# Contributing

Issues and pull requests are welcome.

```bash
./mvnw verify
```

It compiles with all warnings as errors, checks the style in `checkstyle.xml` (lines of at most 120 characters), runs the tests and builds the Javadoc.

Keep a change small, add a test that fails without it, and say what the change does in plain words.

## Releases

The package is installed through JitPack, which builds it from a tag of this repository. A release is made by hand. First run the "Publish" workflow and type the version, as the last check: it checks that the version is the one in `pom.xml` and in `CHANGELOG.md` and that the tag does not exist, and runs the tests. Then create the GitHub release with the plain version (for example `1.0.0`) as its tag. JitPack freezes a version 7 days after it is built, so a fix after that is a new version.
