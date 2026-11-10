var builder = WebApplication.CreateBuilder(args);

builder.Services.AddEndpointsApiExplorer();
builder.Services.AddOpenApi();
builder.Services.AddHealthChecks();

var app = builder.Build();

app.MapGet("/api/v1/ticketing/health", () => Results.Ok(new { status = "ok", service = "ticketing" }))
    .WithName("TicketingHealth");

app.MapGet("/", () => Results.Ok(new { service = "ticketing", version = "0.0.1-stub" }));

app.UseHealthChecks("/health");

app.Run();
