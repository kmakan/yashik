//! Цвета Yashik: разбор и нормализация HEX, контраст, палитра и разрешение
//! настроек тонировки иконок.
//!
//! Чистые функции без Android/Tauri — всё проверяется юнит-тестами на хосте.
//! На Android системный акцент темы читает Kotlin и передаёт HEX сюда же
//! (команда `resolve_tint`), поэтому правило «как в теме» живёт в одном месте.

use serde::{Deserialize, Serialize};
use yashik_model::{TintBg, TintSpec};

/// Простой RGB без альфы.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub struct Rgb {
    pub r: u8,
    pub g: u8,
    pub b: u8,
}

impl Rgb {
    pub const fn new(r: u8, g: u8, b: u8) -> Rgb {
        Rgb { r, g, b }
    }

    /// Относительная яркость по WCAG 2.1 (0.0 — чёрный, 1.0 — белый).
    pub fn luminance(self) -> f64 {
        fn lin(c: u8) -> f64 {
            let c = c as f64 / 255.0;
            if c <= 0.03928 {
                c / 12.92
            } else {
                ((c + 0.055) / 1.055).powf(2.4)
            }
        }
        0.2126 * lin(self.r) + 0.7152 * lin(self.g) + 0.0722 * lin(self.b)
    }

    /// Коэффициент контраста к другому цвету (1.0 .. 21.0).
    pub fn contrast(self, other: Rgb) -> f64 {
        let l1 = self.luminance();
        let l2 = other.luminance();
        let (hi, lo) = if l1 >= l2 { (l1, l2) } else { (l2, l1) };
        (hi + 0.05) / (lo + 0.05)
    }

    /// Линейно смешать два цвета: t = 0 → self, t = 1 → other.
    pub fn mix(self, other: Rgb, t: f64) -> Rgb {
        let t = t.max(0.0).min(1.0);
        let f = |a: u8, b: u8| (a as f64 + (b as f64 - a as f64) * t).round() as u8;
        Rgb::new(f(self.r, other.r), f(self.g, other.g), f(self.b, other.b))
    }

    /// Осветлить (percent > 0) или затемнить (percent < 0) к белому/чёрному.
    pub fn toward(self, target: Rgb, t: f64) -> Rgb {
        self.mix(target, t)
    }

    pub fn to_hex(self) -> String {
        format!("#{:02X}{:02X}{:02X}", self.r, self.g, self.b)
    }
}

/// Разобрать HEX: `#RGB`, `#RRGGBB`, без `#`, с пробелами по краям.
/// Восьмизначные `#RRGGBBAA` и `#AARRGGBB` не поддерживаются намеренно:
/// прозрачность задаётся отдельной настройкой, а не цветом.
pub fn parse_hex(input: &str) -> Result<Rgb, String> {
    let s = input.trim().trim_start_matches('#').trim();
    if s.len() == 3 {
        let mut it = s.chars();
        let expand = |c: char| -> Result<u8, String> {
            let v = c.to_digit(16).ok_or_else(|| format!("не HEX-символ: {c}"))?;
            Ok((v * 17) as u8)
        };
        let r = expand(it.next().unwrap())?;
        let g = expand(it.next().unwrap())?;
        let b = expand(it.next().unwrap())?;
        return Ok(Rgb::new(r, g, b));
    }
    if s.len() != 6 {
        return Err("нужен HEX из 3 или 6 цифр, например #A6C8FF".into());
    }
    if !s.chars().all(|c| c.is_ascii_hexdigit()) {
        return Err("в HEX допустимы только 0-9 и A-F".into());
    }
    let r = u8::from_str_radix(&s[0..2], 16).map_err(|e| e.to_string())?;
    let g = u8::from_str_radix(&s[2..4], 16).map_err(|e| e.to_string())?;
    let b = u8::from_str_radix(&s[4..6], 16).map_err(|e| e.to_string())?;
    Ok(Rgb::new(r, g, b))
}

/// Нормализовать HEX к виду `#RRGGBB` (верхний регистр).
pub fn normalize_hex(input: &str) -> Result<String, String> {
    Ok(parse_hex(input)?.to_hex())
}

/// Похож ли текст на корректный HEX (для валидации полей формы).
pub fn is_hex(input: &str) -> bool {
    parse_hex(input).is_ok()
}

/// Цвет текста с достаточным контрастом на заданном фоне.
pub fn text_on(bg: Rgb) -> Rgb {
    let white = Rgb::new(255, 255, 255);
    let black = Rgb::new(0, 0, 0);
    if white.contrast(bg) >= black.contrast(bg) {
        white
    } else {
        black
    }
}

/// Поднять контраст цвета к фону до `min_ratio`, осветляя или затемняя его.
/// Нужен, чтобы «цвет из темы» оставался виден на выбранном фоне.
pub fn ensure_contrast(fg: Rgb, bg: Rgb, min_ratio: f64) -> Rgb {
    if fg.contrast(bg) >= min_ratio {
        return fg;
    }
    let target = if bg.luminance() > 0.4 {
        Rgb::new(0, 0, 0)
    } else {
        Rgb::new(255, 255, 255)
    };
    let mut best = fg;
    for step in 1..=20 {
        let candidate = fg.mix(target, step as f64 / 20.0);
        best = candidate;
        if candidate.contrast(bg) >= min_ratio {
            return candidate;
        }
    }
    best
}

/// Элемент палитры для быстрого выбора.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct PaletteColor {
    pub name: String,
    pub hex: String,
}

/// Базовая палитра тонов Material-подобных акцентов (проверенные, читаемые на тёмном и светлом).
pub fn palette() -> Vec<PaletteColor> {
    const ITEMS: &[(&str, &str)] = &[
        ("Голубой", "#A6C8FF"),
        ("Синий", "#7AA2F7"),
        ("Индиго", "#A5B4FC"),
        ("Фиолетовый", "#C4B5FD"),
        ("Розовый", "#F0ABFC"),
        ("Малина", "#FDA4AF"),
        ("Красный", "#FCA5A5"),
        ("Оранжевый", "#FDBA74"),
        ("Янтарный", "#FCD34D"),
        ("Жёлтый", "#FDE68A"),
        ("Лайм", "#BEF264"),
        ("Зелёный", "#86EFAC"),
        ("Мятный", "#6EE7B7"),
        ("Бирюзовый", "#5EEAD4"),
        ("Циан", "#67E8F9"),
        ("Небесный", "#7DD3FC"),
        ("Сланец", "#94A3B8"),
        ("Белый", "#F8FAFC"),
    ];
    ITEMS
        .iter()
        .map(|(name, hex)| PaletteColor {
            name: name.to_string(),
            hex: hex.to_string(),
        })
        .collect()
}

/// Производные тона от акцента: от светлого к тёмному (полезно для обводок и фона).
pub fn tones(accent: &str) -> Result<Vec<String>, String> {
    let base = parse_hex(accent)?;
    let white = Rgb::new(255, 255, 255);
    let black = Rgb::new(0, 0, 0);
    let steps = [0.0, 0.12, 0.25, 0.38, 0.5];
    let mut out = Vec::new();
    for t in steps {
        out.push(base.mix(white, t).to_hex());
    }
    for t in [0.12, 0.25, 0.4] {
        out.push(base.mix(black, t).to_hex());
    }
    Ok(out)
}

/// Результат разрешения настроек тонировки: конкретные цвета для отрисовки.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct ResolvedTint {
    /// Включена ли тонировка.
    pub enabled: bool,
    /// Цвет иконки (None при `none`).
    pub color: Option<String>,
    /// Фон под иконкой (None при прозрачном).
    pub background: Option<String>,
    /// Итоговый HEX для CSS-превью или отладки.
    pub css: String,
    /// Исходный режим (для UI).
    pub mode: String,
}

fn argb_hex(rgb: Rgb, opacity: f64) -> String {
    let a = (opacity.max(0.0).min(1.0) * 255.0).round() as u8;
    format!("#{:02X}{:02X}{:02X}{:02X}", a, rgb.r, rgb.g, rgb.b)
}

/// Разрешить настройки тонировки с учётом системной темы.
///
/// * `theme_accent` — акцент системы (уже нормализованный HEX, приходит из Android).
/// * `theme_surface` — фон-поверхность темы (для `tint_bg.kind == "theme"`).
pub fn resolve_tint(
    spec: &TintSpec,
    bg: &TintBg,
    theme_accent: &str,
    theme_surface: &str,
) -> ResolvedTint {
    let accent = parse_hex(theme_accent).unwrap_or(Rgb::new(166, 200, 255));
    let surface = parse_hex(theme_surface).unwrap_or(Rgb::new(39, 49, 65));
    let mode = spec.mode.as_str();
    let (enabled, color_rgb) = match mode {
        "none" => (false, None),
        "custom" => {
            let c = parse_hex(&spec.color).unwrap_or(accent);
            (true, Some(c))
        }
        _ => (true, Some(accent)),
    };

    let background = if !enabled {
        None
    } else {
        let bg_rgb = match bg.kind.as_str() {
            "transparent" => None,
            "custom" => Some(parse_hex(&bg.color).unwrap_or(surface)),
            _ => Some(surface),
        };
        bg_rgb.map(|c| argb_hex(c, bg.opacity as f64))
    };

    // Если фон непрозрачный и сливается с цветом иконки — подправляем контраст.
    let color = match (color_rgb, bg.kind.as_str(), background.as_ref()) {
        (Some(fg), _, Some(_)) if bg.kind != "transparent" => {
            let bg_rgb = match bg.kind.as_str() {
                "custom" => parse_hex(&bg.color).unwrap_or(surface),
                _ => surface,
            };
            let eff_opacity = bg.opacity as f64;
            // На полупрозрачном фоне контраст зависит от обоев — не трогаем цвет.
            if eff_opacity >= 0.6 {
                Some(ensure_contrast(fg, bg_rgb, 3.0).to_hex())
            } else {
                Some(fg.to_hex())
            }
        }
        (Some(fg), _, _) => Some(fg.to_hex()),
        (None, _, _) => None,
    };

    let css = match (&color, &background) {
        (Some(c), Some(b)) => format!("color: {c}; background: {b}"),
        (Some(c), None) => format!("color: {c}; background: transparent"),
        _ => "background: transparent".to_string(),
    };

    ResolvedTint {
        enabled,
        color,
        background,
        css,
        mode: spec.mode.clone(),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_common_hex_forms() {
        assert_eq!(parse_hex("#A6C8FF").unwrap(), Rgb::new(166, 200, 255));
        assert_eq!(parse_hex("a6c8ff").unwrap(), Rgb::new(166, 200, 255));
        assert_eq!(parse_hex("  #abc  ").unwrap(), Rgb::new(0xAA, 0xBB, 0xCC));
        assert_eq!(parse_hex("#fff").unwrap(), Rgb::new(255, 255, 255));
    }

    #[test]
    fn rejects_bad_hex_with_human_message() {
        assert!(parse_hex("#12345").unwrap_err().contains("3 или 6"));
        assert!(parse_hex("#GGGGGG").unwrap_err().contains("0-9"));
        assert!(parse_hex("").is_err());
        assert!(parse_hex("#12345678").is_err());
    }

    #[test]
    fn normalizes_to_upper_six_digits() {
        assert_eq!(normalize_hex(" a6c8ff ").unwrap(), "#A6C8FF");
        assert_eq!(normalize_hex("#f0a").unwrap(), "#FF00AA");
        assert!(is_hex("#abc"));
        assert!(!is_hex("#12"));
    }

    #[test]
    fn contrast_and_text_on() {
        let white = Rgb::new(255, 255, 255);
        let black = Rgb::new(0, 0, 0);
        assert!((white.contrast(black) - 21.0).abs() < 0.01);
        assert_eq!(text_on(black), white);
        assert_eq!(text_on(white), black);
        assert_eq!(text_on(Rgb::new(39, 49, 65)), white);
    }

    #[test]
    fn ensure_contrast_brightens_dark_accent_on_dark_bg() {
        let bg = Rgb::new(20, 20, 20);
        let fg = Rgb::new(30, 30, 60);
        assert!(fg.contrast(bg) < 3.0);
        let fixed = ensure_contrast(fg, bg, 3.0);
        assert!(fixed.contrast(bg) >= 3.0);
    }

    #[test]
    fn ensure_contrast_keeps_already_good_color() {
        let fg = Rgb::new(166, 200, 255);
        let bg = Rgb::new(39, 49, 65);
        assert_eq!(ensure_contrast(fg, bg, 3.0), fg);
    }

    #[test]
    fn palette_has_many_valid_colors() {
        let p = palette();
        assert!(p.len() >= 16);
        for c in &p {
            assert_eq!(normalize_hex(&c.hex).unwrap(), c.hex);
        }
    }

    #[test]
    fn tones_lighten_then_darken() {
        let t = tones("#7AA2F7").unwrap();
        assert_eq!(t.len(), 8);
        let base = parse_hex("#7AA2F7").unwrap();
        let lighter = parse_hex(&t[1]).unwrap();
        let darker = parse_hex(&t[5]).unwrap();
        assert!(lighter.luminance() > base.luminance());
        assert!(darker.luminance() < base.luminance());
    }

    #[test]
    fn resolve_auto_uses_theme_accent() {
        let spec = TintSpec::default();
        let bg = TintBg::default();
        let r = resolve_tint(&spec, &bg, "#A6C8FF", "#273141");
        assert!(r.enabled);
        assert_eq!(r.color.as_deref(), Some("#A6C8FF"));
        assert_eq!(r.background.as_deref(), Some("#FF273141"));
    }

    #[test]
    fn resolve_custom_uses_given_hex() {
        let spec = TintSpec { mode: "custom".into(), color: "ff8800".into(), ..Default::default() };
        let bg = TintBg { kind: "transparent".into(), ..Default::default() };
        let r = resolve_tint(&spec, &bg, "#A6C8FF", "#273141");
        assert_eq!(r.color.as_deref(), Some("#FF8800"));
        assert_eq!(r.background, None);
        assert!(r.css.contains("#FF8800"));
    }

    #[test]
    fn resolve_bad_custom_hex_falls_back_to_accent() {
        let spec = TintSpec { mode: "custom".into(), color: "nope".into(), ..Default::default() };
        let bg = TintBg { kind: "transparent".into(), ..Default::default() };
        let r = resolve_tint(&spec, &bg, "#112233", "#000000");
        assert_eq!(r.color.as_deref(), Some("#112233"));
    }

    #[test]
    fn resolve_none_disables_tint() {
        let spec = TintSpec { mode: "none".into(), ..Default::default() };
        let r = resolve_tint(&spec, &TintBg::default(), "#A6C8FF", "#273141");
        assert!(!r.enabled);
        assert_eq!(r.color, None);
        assert_eq!(r.background, None);
    }

    #[test]
    fn resolve_custom_bg_and_opacity() {
        let spec = TintSpec { mode: "custom".into(), color: "#FFFFFF".into(), ..Default::default() };
        let bg = TintBg { kind: "custom".into(), color: "#101010".into(), opacity: 0.5 };
        let r = resolve_tint(&spec, &bg, "#A6C8FF", "#273141");
        assert_eq!(r.background.as_deref(), Some("#80101010"));
        // При полупрозрачном фоне цвет не подменяется
        assert_eq!(r.color.as_deref(), Some("#FFFFFF"));
    }
}
