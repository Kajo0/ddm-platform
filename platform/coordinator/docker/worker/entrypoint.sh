#!/bin/bash

exec java -Xmx512m -Dspring.profiles.active=nodemaster,worker -jar /apps/node-agent.jar
