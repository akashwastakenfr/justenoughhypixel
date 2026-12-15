use poise::serenity_prelude as serenity;
use rusqlite::{params, Connection, OptionalExtension};
use serenity::{
    ActivityData, ChannelId, CreateEmbed, CreateEmbedFooter, CreateMessage, EditMember, GuildId,
    Timestamp, UserId,
};
use std::sync::Arc;
use std::time::{Duration, SystemTime, UNIX_EPOCH};

type Error = Box<dyn std::error::Error + Send + Sync>;
type Context<'a> = poise::Context<'a, Data, Error>;

const COLOR_OK: u32 = 0x57f287;
const COLOR_ERR: u32 = 0xed4245;
const COLOR_INFO: u32 = 0x5865f2;
const COLOR_NEUTRAL: u32 = 0x2b2d31;
const CODE_TTL_MS: i64 = 120_000;
const CODE_POOL: &[u8] = b"ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

struct Data {
    db_path: String,
    guild_id: GuildId,
    link_channel_id: ChannelId,
    admin_roles: Vec<u64>,
}

struct LinkRow {
    discord_id: String,
    minecraft_ign: Option<String>,
    is_verified: bool,
    linked_at: Option<i64>,
    last_verified: Option<i64>,
}

fn now_ms() -> i64 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .unwrap_or_default()
        .as_millis() as i64
}

fn open_db(path: &str) -> rusqlite::Result<Connection> {
    let conn = Connection::open(path)?;
    conn.busy_timeout(Duration::from_millis(5000))?;
    conn.execute_batch(
        "PRAGMA foreign_keys=ON;
         CREATE TABLE IF NOT EXISTS discord_codes (
            code TEXT PRIMARY KEY,
            discord_id TEXT NOT NULL,
            used INTEGER NOT NULL DEFAULT 0,
            used_by TEXT,
            used_at INTEGER,
            created_at INTEGER NOT NULL
         );
         CREATE TABLE IF NOT EXISTS discord_links (
            discord_id TEXT PRIMARY KEY,
            minecraft_uuid TEXT UNIQUE,
            minecraft_ign TEXT,
            minecraft_name_lower TEXT UNIQUE,
            is_verified INTEGER NOT NULL DEFAULT 0,
            linked_at INTEGER,
            last_verified INTEGER,
            unlinked_at INTEGER,
            nickname_synced_at INTEGER
         );
         CREATE INDEX IF NOT EXISTS idx_discord_links_ign ON discord_links(minecraft_ign);
         CREATE INDEX IF NOT EXISTS idx_discord_links_lower ON discord_links(minecraft_name_lower);
         CREATE TABLE IF NOT EXISTS discord_link_history (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            discord_id TEXT NOT NULL,
            minecraft_ign TEXT,
            linked_at INTEGER,
            status TEXT
         );
         CREATE INDEX IF NOT EXISTS idx_discord_history_discord ON discord_link_history(discord_id);
         CREATE INDEX IF NOT EXISTS idx_discord_history_ign ON discord_link_history(minecraft_ign);",
    )?;
    Ok(conn)
}

fn base_embed(color: u32) -> CreateEmbed {
    CreateEmbed::new().color(color).timestamp(Timestamp::now())
}

fn field_value(value: Option<String>) -> String {
    match value {
        Some(v) if !v.is_empty() => v,
        _ => "Unknown".to_string(),
    }
}

fn ts_date(ms: Option<i64>) -> String {
    match ms {
        Some(ms) if ms > 0 => format!("<t:{}:d>", ms / 1000),
        _ => "unknown".to_string(),
    }
}

fn ts_full(ms: Option<i64>) -> String {
    match ms {
        Some(ms) if ms > 0 => format!("<t:{}:F>", ms / 1000),
        _ => "N/A".to_string(),
    }
}

fn parse_user_id(value: &str) -> Option<UserId> {
    value.parse::<u64>().ok().map(UserId::new)
}

async fn user_tag(http: &serenity::Http, discord_id: &str) -> String {
    if let Some(id) = parse_user_id(discord_id) {
        if let Ok(user) = http.get_user(id).await {
            return format!("@{}", user.name);
        }
    }
    discord_id.to_string()
}

fn read_link_row(row: &rusqlite::Row<'_>) -> rusqlite::Result<LinkRow> {
    Ok(LinkRow {
        discord_id: row.get(0)?,
        minecraft_ign: row.get(1)?,
        is_verified: row.get::<_, i64>(2)? == 1,
        linked_at: row.get(3)?,
        last_verified: row.get(4)?,
    })
}

fn find_current_by_ign(conn: &Connection, ign: &str) -> rusqlite::Result<Option<LinkRow>> {
    let pattern = ign.to_string();
    conn.query_row(
        "SELECT discord_id, minecraft_ign, is_verified, linked_at, last_verified
         FROM discord_links
         WHERE minecraft_ign = ?1 COLLATE NOCASE
         ORDER BY is_verified DESC, last_verified DESC, linked_at DESC
         LIMIT 1",
        params![pattern],
        read_link_row,
    )
    .optional()
}

fn find_current_by_discord(conn: &Connection, discord_id: &str) -> rusqlite::Result<Option<LinkRow>> {
    conn.query_row(
        "SELECT discord_id, minecraft_ign, is_verified, linked_at, last_verified
         FROM discord_links WHERE discord_id = ?1",
        params![discord_id],
        read_link_row,
    )
    .optional()
}

fn find_current_by_identifier(conn: &Connection, identifier: &str) -> rusqlite::Result<Option<LinkRow>> {
    conn.query_row(
        "SELECT discord_id, minecraft_ign, is_verified, linked_at, last_verified
         FROM discord_links
         WHERE discord_id = ?1 OR minecraft_ign = ?1 COLLATE NOCASE
         ORDER BY is_verified DESC, last_verified DESC, linked_at DESC
         LIMIT 1",
        params![identifier],
        read_link_row,
    )
    .optional()
}

async fn is_admin(ctx: Context<'_>) -> bool {
    let Some(member) = ctx.author_member().await else {
        return false;
    };
    let roles = &ctx.data().admin_roles;
    member.roles.iter().any(|role| roles.contains(&role.get()))
}

fn generate_code() -> String {
    use rand::Rng;
    let mut rng = rand::thread_rng();
    (0..6)
        .map(|_| CODE_POOL[rng.gen_range(0..CODE_POOL.len())] as char)
        .collect()
}

fn guide_embed(link_channel_id: ChannelId) -> CreateEmbed {
    base_embed(COLOR_INFO)
        .title("How to verify your Minecraft account")
        .description("Follow these steps to connect your Discord account to your in-game name.")
        .field(
            "1. Generate a code",
            format!(
                "Go to <#{}> and run `/discord link`. You will get a private 6-character code.",
                link_channel_id.get()
            ),
            false,
        )
        .field(
            "2. Use it in game",
            "Join the server and run `/link XXXXXX` with the exact code you received.",
            false,
        )
        .field(
            "3. Wait for sync",
            "After the command succeeds, your Discord account is linked and your nickname updates shortly after.",
            false,
        )
        .field(
            "Need to remove it?",
            "Run `/unlink` in game whenever you want to disconnect the account.",
            false,
        )
        .field(
            "Code expired?",
            "Codes last 2 minutes. Generate a new one with `/discord link`.",
            false,
        )
        .footer(CreateEmbedFooter::new(
            "Each code is single-use and tied to your Discord account.",
        ))
}

/// Link your Discord account to Minecraft
#[poise::command(slash_command, subcommands("link"))]
async fn discord(_ctx: Context<'_>) -> Result<(), Error> {
    Ok(())
}

/// Generate a verification code
#[poise::command(slash_command)]
async fn link(ctx: Context<'_>) -> Result<(), Error> {
    let data = ctx.data();
    let channel = ctx.channel_id();
    if channel.get() != data.link_channel_id.get() {
        let embed = base_embed(COLOR_ERR).description(format!(
            "This only works in <#{}>.",
            data.link_channel_id.get()
        ));
        ctx.send(poise::CreateReply::default().embed(embed).ephemeral(true))
            .await?;
        return Ok(());
    }

    ctx.defer_ephemeral().await?;
    let discord_id = ctx.author().id.get().to_string();
    let now = now_ms();

    let reply = {
        let conn = open_db(&data.db_path)?;
        conn.execute("DELETE FROM discord_codes WHERE created_at < ?1", params![now - CODE_TTL_MS])?;

        if let Some(existing) = find_current_by_discord(&conn, &discord_id)?
            .filter(|row| row.is_verified && row.minecraft_ign.is_some())
        {
            let embed = base_embed(COLOR_NEUTRAL).description(format!(
                "You're already linked to **{}**.",
                existing.minecraft_ign.unwrap_or_default()
            ));
            Some(embed)
        } else {
            let mut code = generate_code();
            let mut attempts = 0;
            while attempts < 5 {
                let exists: bool = conn.query_row(
                    "SELECT EXISTS(SELECT 1 FROM discord_codes WHERE code = ?1)",
                    params![&code],
                    |row| row.get(0),
                )?;
                if !exists {
                    break;
                }
                code = generate_code();
                attempts += 1;
            }
            conn.execute(
                "INSERT INTO discord_codes(code, discord_id, used, created_at) VALUES(?1, ?2, 0, ?3)",
                params![&code, &discord_id, now],
            )?;
            let expires = (now / 1000) + 120;
            Some(
                base_embed(COLOR_OK)
                    .title("Verification Code")
                    .description(format!("```\n{}\n```", code))
                    .field("In-game command", format!("`/link {}`", code), true)
                    .field("Expires", format!("<t:{}:R>", expires), true)
                    .footer(CreateEmbedFooter::new("Do not share this code.")),
            )
        }
    };

    if let Some(embed) = reply {
        ctx.send(poise::CreateReply::default().embed(embed)).await?;
    }
    Ok(())
}

/// Post the Minecraft verification guide in this channel
#[poise::command(slash_command)]
async fn howtoverify(ctx: Context<'_>) -> Result<(), Error> {
    let embed = guide_embed(ctx.data().link_channel_id);
    ctx.channel_id()
        .send_message(
            ctx.serenity_context().http.as_ref(),
            CreateMessage::new().embed(embed),
        )
        .await?;
    ctx.send(
        poise::CreateReply::default()
            .content("Posted the verification guide in this channel.")
            .ephemeral(true),
    )
    .await?;
    Ok(())
}

/// [Admin] Find a Discord account by Minecraft IGN
#[poise::command(slash_command)]
async fn discordsearch(
    ctx: Context<'_>,
    #[description = "Minecraft username"] ign: String,
) -> Result<(), Error> {
    if !is_admin(ctx).await {
        ctx.send(
            poise::CreateReply::default()
                .content("No permission.")
                .ephemeral(true),
        )
        .await?;
        return Ok(());
    }
    ctx.defer_ephemeral().await?;

    let link = {
        let conn = open_db(&ctx.data().db_path)?;
        find_current_by_ign(&conn, &ign)?
    };

    let embed = match link {
        None => base_embed(COLOR_ERR).description(format!("No account linked to **{}**.", ign)),
        Some(link) => {
            let dc_id = link.discord_id.clone();
            let tag = user_tag(ctx.serenity_context().http.as_ref(), &dc_id).await;
            base_embed(COLOR_INFO)
                .title("Search Result")
                .field("IGN", field_value(link.minecraft_ign.clone()), true)
                .field("Discord", tag, true)
                .field("Discord ID", dc_id, true)
                .field("Verified", if link.is_verified { "Yes" } else { "No" }, true)
                .field("Linked At", ts_full(link.linked_at), true)
        }
    };
    ctx.send(poise::CreateReply::default().embed(embed)).await?;
    Ok(())
}

/// [Admin] Check if a user is verified
#[poise::command(slash_command)]
async fn isverified(
    ctx: Context<'_>,
    #[description = "Discord ID or Minecraft IGN"] identifier: String,
) -> Result<(), Error> {
    if !is_admin(ctx).await {
        ctx.send(
            poise::CreateReply::default()
                .content("No permission.")
                .ephemeral(true),
        )
        .await?;
        return Ok(());
    }
    ctx.defer_ephemeral().await?;

    let link = {
        let conn = open_db(&ctx.data().db_path)?;
        find_current_by_identifier(&conn, &identifier)?
    };

    let embed = match link {
        None => base_embed(COLOR_ERR).description(format!("No account found for `{}`.", identifier)),
        Some(link) => {
            let dc_tag = user_tag(ctx.serenity_context().http.as_ref(), &link.discord_id).await;
            let status_line = if link.is_verified {
                format!(
                    "Yes. User **{}** is verified.",
                    link.minecraft_ign.clone().unwrap_or_else(|| "Unknown".into())
                )
            } else {
                format!(
                    "No. User **{}** is not verified.",
                    link.minecraft_ign.clone().unwrap_or_else(|| "Unknown".into())
                )
            };
            let mut embed = base_embed(if link.is_verified { COLOR_OK } else { COLOR_NEUTRAL })
                .title("Verification Status")
                .field("Status", status_line, false)
                .field("IGN", field_value(link.minecraft_ign.clone()), true)
                .field("Discord", dc_tag, true)
                .field("\u{200b}", "\u{200b}", true)
                .field("Date of Verification", ts_full(link.last_verified), false);
            if !link.is_verified {
                embed = embed.color(COLOR_NEUTRAL);
            }
            embed
        }
    };
    ctx.send(poise::CreateReply::default().embed(embed)).await?;
    Ok(())
}

/// [Admin] View Minecraft link history for a Discord account
#[poise::command(slash_command)]
async fn historydc(
    ctx: Context<'_>,
    #[description = "Discord user ID"] id: String,
) -> Result<(), Error> {
    if !is_admin(ctx).await {
        ctx.send(
            poise::CreateReply::default()
                .content("No permission.")
                .ephemeral(true),
        )
        .await?;
        return Ok(());
    }
    ctx.defer_ephemeral().await?;

    // entries: (ign, linked_at, status)
    let mut entries: Vec<(String, Option<i64>, String)> = Vec::new();
    {
        let conn = open_db(&ctx.data().db_path)?;
        if let Some(current) = find_current_by_discord(&conn, &id)? {
            if let Some(ign) = current.minecraft_ign {
                entries.push((
                    ign,
                    current.linked_at,
                    if current.is_verified { "active".into() } else { "unlinked".into() },
                ));
            }
        }
        let mut stmt = conn.prepare(
            "SELECT minecraft_ign, linked_at, status FROM discord_link_history WHERE discord_id = ?1",
        )?;
        let rows = stmt.query_map(params![&id], |row| {
            Ok((
                row.get::<_, Option<String>>(0)?,
                row.get::<_, Option<i64>>(1)?,
                row.get::<_, Option<String>>(2)?,
            ))
        })?;
        for row in rows {
            let (ign, linked_at, status) = row?;
            if let Some(ign) = ign {
                entries.push((ign, linked_at, status.unwrap_or_else(|| "unknown".into())));
            }
        }
    }

    entries.retain(|(ign, _, _)| !ign.is_empty());
    entries.sort_by(|a, b| b.1.unwrap_or(0).cmp(&a.1.unwrap_or(0)));
    entries.dedup_by(|a, b| a.0 == b.0 && a.1 == b.1 && a.2 == b.2);

    if entries.is_empty() {
        let embed = base_embed(COLOR_ERR).description(format!("No history found for Discord ID `{}`.", id));
        ctx.send(poise::CreateReply::default().embed(embed)).await?;
        return Ok(());
    }

    let tag = user_tag(ctx.serenity_context().http.as_ref(), &id).await;
    let total = entries.len();
    let rows: Vec<String> = entries
        .iter()
        .take(15)
        .map(|(ign, linked_at, status)| {
            format!("**{}** | {} | `{}`", ign, ts_date(*linked_at), status)
        })
        .collect();
    let footer = format!("{} total{}", total, if total > 15 { " | showing 15" } else { "" });
    let embed = base_embed(COLOR_INFO)
        .title(format!("History for {}", tag))
        .description(rows.join("\n"))
        .footer(CreateEmbedFooter::new(footer));
    ctx.send(poise::CreateReply::default().embed(embed)).await?;
    Ok(())
}

/// [Admin] View Discord link history for a Minecraft account
#[poise::command(slash_command)]
async fn historymc(
    ctx: Context<'_>,
    #[description = "Minecraft IGN"] ign: String,
) -> Result<(), Error> {
    if !is_admin(ctx).await {
        ctx.send(
            poise::CreateReply::default()
                .content("No permission.")
                .ephemeral(true),
        )
        .await?;
        return Ok(());
    }
    ctx.defer_ephemeral().await?;

    // entries: (discord_id, linked_at, status)
    let mut entries: Vec<(String, Option<i64>, String)> = Vec::new();
    {
        let conn = open_db(&ctx.data().db_path)?;
        {
            let mut stmt = conn.prepare(
                "SELECT discord_id, linked_at, is_verified FROM discord_links
                 WHERE minecraft_ign = ?1 COLLATE NOCASE",
            )?;
            let rows = stmt.query_map(params![&ign], |row| {
                Ok((
                    row.get::<_, String>(0)?,
                    row.get::<_, Option<i64>>(1)?,
                    row.get::<_, i64>(2)? == 1,
                ))
            })?;
            for row in rows {
                let (discord_id, linked_at, verified) = row?;
                entries.push((
                    discord_id,
                    linked_at,
                    if verified { "active".into() } else { "unlinked".into() },
                ));
            }
        }
        {
            let mut stmt = conn.prepare(
                "SELECT discord_id, linked_at, status FROM discord_link_history
                 WHERE minecraft_ign = ?1 COLLATE NOCASE",
            )?;
            let rows = stmt.query_map(params![&ign], |row| {
                Ok((
                    row.get::<_, String>(0)?,
                    row.get::<_, Option<i64>>(1)?,
                    row.get::<_, Option<String>>(2)?,
                ))
            })?;
            for row in rows {
                let (discord_id, linked_at, status) = row?;
                entries.push((discord_id, linked_at, status.unwrap_or_else(|| "unknown".into())));
            }
        }
    }

    entries.retain(|(discord_id, _, _)| !discord_id.is_empty());
    entries.sort_by(|a, b| b.1.unwrap_or(0).cmp(&a.1.unwrap_or(0)));
    entries.dedup_by(|a, b| a.0 == b.0 && a.1 == b.1 && a.2 == b.2);

    if entries.is_empty() {
        let embed = base_embed(COLOR_ERR).description(format!("No history found for **{}**.", ign));
        ctx.send(poise::CreateReply::default().embed(embed)).await?;
        return Ok(());
    }

    let total = entries.len();
    let http = ctx.serenity_context().http.clone();
    let mut rows: Vec<String> = Vec::new();
    for (discord_id, linked_at, status) in entries.iter().take(15) {
        let tag = user_tag(http.as_ref(), discord_id).await;
        rows.push(format!("{} | {} | `{}`", tag, ts_date(*linked_at), status));
    }
    let footer = format!("{} total{}", total, if total > 15 { " | showing 15" } else { "" });
    let embed = base_embed(COLOR_INFO)
        .title(format!("History for {}", ign))
        .description(rows.join("\n"))
        .footer(CreateEmbedFooter::new(footer));
    ctx.send(poise::CreateReply::default().embed(embed)).await?;
    Ok(())
}

async fn on_error(error: poise::FrameworkError<'_, Data, Error>) {
    match error {
        poise::FrameworkError::Setup { error, .. } => eprintln!("Failed to start bot: {:?}", error),
        poise::FrameworkError::Command { error, ctx, .. } => {
            eprintln!("Error in command `{}`: {:?}", ctx.command().qualified_name, error);
            let payload = poise::CreateReply::default()
                .content("Something went wrong.")
                .ephemeral(true);
            let _ = ctx.send(payload).await;
        }
        error => {
            if let Err(e) = poise::builtins::on_error(error).await {
                eprintln!("Error while handling error: {}", e);
            }
        }
    }
}

async fn poll_unsynced_nicknames(http: &serenity::Http, db_path: &str, guild_id: GuildId) {
    let pending: Vec<(String, String, i64)> = match open_db(db_path).and_then(|conn| {
        let mut stmt = conn.prepare(
            "SELECT discord_id, minecraft_ign, last_verified FROM discord_links
             WHERE is_verified = 1
               AND discord_id IS NOT NULL AND minecraft_ign IS NOT NULL
               AND (nickname_synced_at IS NULL OR last_verified > nickname_synced_at)
             ORDER BY last_verified ASC
             LIMIT 25",
        )?;
        let rows = stmt.query_map([], |row| {
            Ok((
                row.get::<_, String>(0)?,
                row.get::<_, String>(1)?,
                row.get::<_, Option<i64>>(2)?.unwrap_or(0),
            ))
        })?;
        rows.collect::<rusqlite::Result<Vec<_>>>()
    }) {
        Ok(rows) => rows,
        Err(e) => {
            eprintln!("[watcher] failed to read pending links: {}", e);
            return;
        }
    };

    for (discord_id, ign, _last_verified) in pending {
        let Some(user_id) = parse_user_id(&discord_id) else {
            continue;
        };
        let Ok(member) = http.get_member(guild_id, user_id).await else {
            continue;
        };
        let already_matches = member.nick.as_deref() == Some(ign.as_str());
        if !already_matches {
            if let Err(e) = http
                .edit_member(guild_id, user_id, &EditMember::new().nickname(&ign), None)
                .await
            {
                eprintln!("[watcher] failed to set nickname for {}: {}", discord_id, e);
                continue;
            }
        }
        let _ = open_db(db_path).and_then(|conn| {
            conn.execute(
                "UPDATE discord_links SET nickname_synced_at = ?1 WHERE discord_id = ?2",
                params![now_ms(), &discord_id],
            )
        });
    }
}

fn spawn_nickname_watcher(http: Arc<serenity::Http>, db_path: String, guild_id: GuildId) {
    tokio::spawn(async move {
        let mut interval = tokio::time::interval(Duration::from_secs(5));
        loop {
            interval.tick().await;
            poll_unsynced_nicknames(&http, &db_path, guild_id).await;
        }
    });
}

#[tokio::main]
async fn main() {
    dotenvy::dotenv().ok();

    let token = match std::env::var("DISCORD_TOKEN") {
        Ok(token) if !token.trim().is_empty() => token,
        _ => {
            eprintln!("DISCORD_TOKEN is not set. Provide it in the environment or a .env file.");
            std::process::exit(1);
        }
    };
    let guild_id = GuildId::new(
        std::env::var("GUILD_ID")
            .expect("GUILD_ID env var is required")
            .parse::<u64>()
            .expect("GUILD_ID must be a numeric Discord guild ID"),
    );
    let link_channel_id = ChannelId::new(
        std::env::var("LINK_CHANNEL_ID")
            .expect("LINK_CHANNEL_ID env var is required")
            .parse::<u64>()
            .expect("LINK_CHANNEL_ID must be a numeric Discord channel ID"),
    );
    let admin_roles: Vec<u64> = std::env::var("ADMIN_ROLE_IDS")
        .unwrap_or_default()
        .split(',')
        .filter_map(|s| s.trim().parse::<u64>().ok())
        .collect();
    let db_path = std::env::var("SQLITE_PATH")
        .ok()
        .filter(|s| !s.trim().is_empty())
        .unwrap_or_else(|| "data/justenoughhypixel.db".to_string());

    let intents = serenity::GatewayIntents::GUILDS;

    let options = poise::FrameworkOptions {
        commands: vec![
            discord(),
            howtoverify(),
            discordsearch(),
            isverified(),
            historydc(),
            historymc(),
        ],
        command_check: Some(|ctx| {
            Box::pin(async move {
                Ok(ctx.guild_id().map(|g| g.get()) == Some(ctx.data().guild_id.get()))
            })
        }),
        on_error: |error| Box::pin(on_error(error)),
        ..Default::default()
    };

    let setup_db_path = db_path.clone();
    let framework = poise::Framework::builder()
        .options(options)
        .setup(move |ctx, _ready, framework| {
            Box::pin(async move {
                ctx.set_activity(Some(ActivityData::watching("/discord link")));
                poise::builtins::register_in_guild(
                    ctx.http.as_ref(),
                    &framework.options().commands,
                    guild_id,
                )
                .await?;
                spawn_nickname_watcher(ctx.http.clone(), setup_db_path.clone(), guild_id);
                println!("[bot] online, commands registered in guild {}", guild_id.get());
                Ok(Data {
                    db_path: setup_db_path,
                    guild_id,
                    link_channel_id,
                    admin_roles,
                })
            })
        })
        .build();

    let client = serenity::ClientBuilder::new(token, intents)
        .framework(framework)
        .await;
    match client {
        Ok(mut client) => {
            if let Err(e) = client.start().await {
                eprintln!("Bot stopped with error: {}", e);
            }
        }
        Err(e) => eprintln!("Failed to build Discord client: {}", e),
    }
}
