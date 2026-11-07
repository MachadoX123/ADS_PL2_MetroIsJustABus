# ─── Build stage ────────────────────────────────────────────────────────────
FROM mcr.microsoft.com/dotnet/sdk:8.0 AS build
WORKDIR /src

COPY *.sln .
COPY */*.csproj ./
RUN for f in */*.csproj; do mkdir -p "$(dirname "$f")"; mv "$f" "$(dirname "$f")/"; done
RUN dotnet restore

COPY . .
RUN dotnet publish -c Release -o /app/publish --no-restore

# ─── Production stage ───────────────────────────────────────────────────────
FROM mcr.microsoft.com/dotnet/aspnet:8.0 AS production

RUN apt-get update && apt-get install -y curl && rm -rf /var/lib/apt/lists/*

WORKDIR /app
COPY --from=build /app/publish .

ARG BUILD_SHA=unknown
ARG BUILD_TIME=unknown
LABEL org.opencontainers.image.revision="${BUILD_SHA}"
LABEL org.opencontainers.image.created="${BUILD_TIME}"

EXPOSE 8080

ENTRYPOINT ["dotnet", "Disruptions.dll"]

HEALTHCHECK --interval=10s --timeout=5s --retries=12 --start-period=20s \
  CMD curl -f http://localhost:8080/api/v1/disruptions/health || exit 1
