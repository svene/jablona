# Releasing

The Maven modules are released together to Maven Central (namespace `io.github.svene`) through the Central Portal with
`central-publishing-maven-plugin`. A deployment is uploaded and validated, but **not** published automatically
(`autoPublish=false`): you publish it on https://central.sonatype.com/publishing/deployments. A version on Maven Central
can't be changed or deleted.

Uploaded: `jablona-parent`, `jablona`, `jablona-translator`, `jablona-maven-plugin`, `jablona-quarkus`,
`jablona-quarkus-deployment`. Not uploaded: `hono-comparison`, the two example modules, and the IntelliJ plugin, a
Gradle build of its own with the same version: its zip is attached to the GitHub release.

## One-time setup

The Central account, the user token and the GPG key are the ones of tta-libs; its
[MAVEN-CENTRAL-SETUP.md](https://github.com/svene/2026-12-18_tta-libs/blob/main/MAVEN-CENTRAL-SETUP.md) describes them.
A new repo only needs the four secrets that `.github/workflows/release.yml` uses:

```
gh secret set CENTRAL_TOKEN_USERNAME -R svene/jablona
gh secret set CENTRAL_TOKEN_PASSWORD -R svene/jablona
gpg --armor --export-secret-keys 7B0FDAE100BADE384211AF92A2FFF1A8F46FACDE | gh secret set GPG_PRIVATE_KEY -R svene/jablona
gh secret set GPG_PASSPHRASE -R svene/jablona
```

## Before a release

- `mvn verify`, and the release profile without signing or uploading: `mvn -Prelease verify -Dgpg.skip`.
- To see what would be uploaded, set the release version and run
  `mvn -Prelease deploy -DskipUpload=true -Dgpg.skip -DskipTests`; it writes `target/central-publishing/central-bundle.zip`.
- `mvn install` puts the snapshot into `~/.m2`. Try it in a project that uses Jablona.

## A release

```
mvn versions:set -DnewVersion=0.1.0 -DgenerateBackupPoms=false
git commit -am "Release 0.1.0" && git tag v0.1.0
mvn versions:set -DnewVersion=0.2.0-SNAPSHOT -DgenerateBackupPoms=false
git commit -am "Next development version: 0.2.0-SNAPSHOT"
git push origin main v0.1.0
```

The tag starts `.github/workflows/release.yml`, which signs and uploads, and then
creates the GitHub release with the IntelliJ plugin. Then publish the validated deployment on the
Central Portal, and set the version in the README's "Use" section.

To upload from this computer instead, run `mvn -Prelease deploy` on the tagged commit. Do only one of the two: pushing
the tag uploads as well.
