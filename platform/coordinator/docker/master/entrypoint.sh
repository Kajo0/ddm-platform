#!/bin/bash

exec java -Xmx512m -Dspring.profiles.active=nodemaster,master -jar /apps/node-agent.jar
