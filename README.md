Anghammarad
===========

> …every undelivered message is a piece of space-time that lacks
> another end, a little bundle of effort and emotion floating freely.
> 
> ~ Terry Pratchett

Notification service for the Guardian's dev teams.

## Usage

### Scala Client

[![anghammarad-client Scala version support](https://index.scala-lang.org/guardian/anghammarad/anghammarad-client/latest-by-scala-version.svg?platform=jvm)](https://index.scala-lang.org/guardian/anghammarad/anghammarad-client)

[GitHub Release notes](https://github.com/guardian/anghammarad/releases) - [Changelist](CHANGES.md)

To use Anghammarad from your project, include its client library in
your sbt dependencies.

```
"com.gu" %% "anghammarad-client" % <latest-version>
```

The Anghammarad client contains a function that will send a notification.

```scala
import com.gu.anghammarad.Anghammarad
import com.gu.anghammarad.models._

Anghammarad.notify( ... )
```

Details about the function's arguments are available in the javadoc.

### Mappings

You can find Anghammarad's latest mappings in [Anghammarad's config](https://github.com/guardian/anghammarad-config). Please ask DevX if you need help accessing this or updating your team's config. For implementation examples, feel free to look at recent PRs.

### Required AWS permissions 

To use Anghammarad your project will need AWS IAM permissions to publish to an SNS topic. This change in your project's cloudformation will be a AWS::IAM::Policy
and it will require the sns:Publish action. Here is an [example](https://github.com/guardian/security-hq/blob/f2486009cd115eb6b8af8bae42fd8421e03a4e6c/cloudformation/watched-account.template.yaml#L194).

### Testing your notification

A test [google group](https://groups.google.com/a/guardian.co.uk/g/anghammarad.test.alerts) has been created, so that you can test your notification. The stack for this is called "testing-alerts". You can also find this in the Anghammarad config in S3.

You can try out your local changes by obtaining "Deploy Tools" developer credentials from Janus and running:

```shell
sbt "project dev" "run fields --config-stage CODE --targets Stack=testing-alerts --subject my_test_message --message testing --source test_user --email"
```

This will use `AnghammaradService.run` to send a message to the test group indicated above.

If you need to invoke the Lambda function (for example to test IAM permissions), in `CODE` or `PROD` you can also publish a message to one of Anghammarad's SNS topics by running:

```shell
# Set the ENV ("CODE" or "PROD")
ENV="CODE"
# Get the SNS topic for a particular environment from SSM: 
TOPIC_ARN=$(aws ssm get-parameter --name /$ENV/deploy/amigo/anghammarad.sns.topicArn --region eu-west-1 --profile deployTools | jq -r ".Parameter.Value")
# Send a notification to the topic using the --use-topic $TOPIC_ARN flag
sbt "project dev" "run fields --config-stage CODE --targets Stack=testing-alerts --subject my_test_message --message testing --source test_user --email --use-topic $TOPIC_ARN"
```

This will use `Anhammarad.notify` from the client project, allowing you to test it is working as expected as well as being able to test `CODE` & `PROD` are behaving.

### Node Client

Follow the instructions in the [node client README](./anghammarad-client-node/README.md).

## Formatting

The Scala code and sbt files are formatted with scalafmt, and CI fails if any of them are not. To format everything, run:

```shell
sbt scalafmtAll scalafmtSbt
```

## Releasing the Scala client

This repo uses [`gha-scala-library-release-workflow`](https://github.com/guardian/gha-scala-library-release-workflow)
to automate publishing the Scala client (both full & preview releases) - see
[**Making a Release**](https://github.com/guardian/gha-scala-library-release-workflow/blob/main/docs/making-a-release.md).

You can run this workflow from Github Actions. It will automatically determine the next version number based on the changes that have been made.

## Releasing the Node client

Follow the instructions in the [node client README](./anghammarad-client-node/README.md)
