var builder = WebApplication.CreateBuilder(args);

builder.Services.AddEndpointsApiExplorer();
builder.Services.AddOpenApi();
builder.Services.AddHealthChecks();

var app = builder.Build();

app.MapGet("/api/v1/disruptions/health", () => Results.Ok(new { status = "ok", service = "disruptions" }))
    .WithName("DisruptionsHealth");

app.MapGet("/", () => Results.Ok(new { service = "disruptions", version = "0.0.1-stub" }));

app.UseHealthChecks("/health");

app.Run();
