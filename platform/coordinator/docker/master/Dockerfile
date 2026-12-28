FROM eclipse-temurin:25-jre

COPY apps/node-agent.jar apps/app-runner-java.jar /apps/
COPY entrypoint.sh /

EXPOSE 7100

ENTRYPOINT ["/bin/bash", "/entrypoint.sh"]
