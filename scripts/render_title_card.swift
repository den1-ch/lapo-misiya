#!/usr/bin/env swift
import AppKit
import CoreGraphics
import Foundation

// Renders a crisp 1920x1080 transparent RGBA title card overlay for Scene 06
// positioned strictly inside the verified twilight-sky Safe Area (x: 43%..85%, y: 14%..58%).
// Usage: swift -module-cache-path /tmp/swift_modcache scripts/render_title_card.swift [output_png_path]

let outPath = CommandLine.arguments.count > 1
    ? CommandLine.arguments[1]
    : "media/trailer/shared/title_card_uk.png"

let logicalWidth = 1280
let logicalHeight = 720
let scale: CGFloat = 1.5
let width = Int(CGFloat(logicalWidth) * scale)   // 1920
let height = Int(CGFloat(logicalHeight) * scale) // 1080

guard let rep = NSBitmapImageRep(
    bitmapDataPlanes: nil,
    pixelsWide: width,
    pixelsHigh: height,
    bitsPerSample: 8,
    samplesPerPixel: 4,
    hasAlpha: true,
    isPlanar: false,
    colorSpaceName: .deviceRGB,
    bytesPerRow: 0,
    bitsPerPixel: 0
) else {
    fputs("Failed to create bitmap image rep\n", stderr)
    exit(1)
}
rep.size = NSSize(width: logicalWidth, height: logicalHeight)

NSGraphicsContext.saveGraphicsState()
guard let nsCtx = NSGraphicsContext(bitmapImageRep: rep) else {
    fputs("Failed to create graphics context\n", stderr)
    exit(1)
}
NSGraphicsContext.current = nsCtx
let ctx = nsCtx.cgContext

// Native AppKit bottom-left origin keeps NSAttributedString upright and crisp.
// Helper converts top-down (x, yTop, w, h) in 1280x720 logical space into native AppKit CGRect.
func topRect(_ x: CGFloat, _ yTop: CGFloat, _ w: CGFloat, _ h: CGFloat) -> CGRect {
    return CGRect(x: x, y: CGFloat(logicalHeight) - yTop - h, width: w, height: h)
}

ctx.clear(CGRect(x: 0, y: 0, width: logicalWidth, height: logicalHeight))

func roundedFont(size: CGFloat, weight: NSFont.Weight) -> NSFont {
    let base = NSFont.systemFont(ofSize: size, weight: weight)
    if let desc = base.fontDescriptor.withDesign(.rounded),
       let rounded = NSFont(descriptor: desc, size: size) {
        return rounded
    }
    return base
}

func drawCenteredText(
    _ text: String,
    font: NSFont,
    color: NSColor,
    centerX: CGFloat,
    yTop: CGFloat,
    shadowColor: NSColor? = nil,
    shadowBlur: CGFloat = 0,
    shadowOffsetY: CGFloat = 2
) {
    let para = NSMutableParagraphStyle()
    para.alignment = .center
    var attrs: [NSAttributedString.Key: Any] = [
        .font: font,
        .foregroundColor: color,
        .paragraphStyle: para,
    ]
    if let sc = shadowColor {
        let sh = NSShadow()
        sh.shadowColor = sc
        sh.shadowBlurRadius = shadowBlur
        sh.shadowOffset = NSSize(width: 0, height: -shadowOffsetY)
        attrs[.shadow] = sh
    }
    let nsStr = NSAttributedString(string: text, attributes: attrs)
    let sz = nsStr.size()
    let rect = topRect(centerX - (sz.width + 6) / 2.0, yTop, sz.width + 6, sz.height + 4)
    nsStr.draw(in: rect)
}

// Card bounds strictly inside Safe Area (x: 560..1076, yTop: 112..406)
let cardX: CGFloat = 560
let cardYTop: CGFloat = 112
let cardW: CGFloat = 516
let cardH: CGFloat = 294
let cardRect = topRect(cardX, cardYTop, cardW, cardH)
let cardRadius: CGFloat = 28
let cx = cardX + cardW / 2.0

// Soft ambient drop shadow behind translucent twilight card
ctx.saveGState()
let cardPath = CGPath(roundedRect: cardRect, cornerWidth: cardRadius, cornerHeight: cardRadius, transform: nil)
ctx.setShadow(offset: CGSize(width: 0, height: -10), blur: 28, color: NSColor(calibratedRed: 0.04, green: 0.07, blue: 0.18, alpha: 0.50).cgColor)
ctx.setFillColor(NSColor(calibratedRed: 0.08, green: 0.13, blue: 0.28, alpha: 0.68).cgColor)
ctx.addPath(cardPath)
ctx.fillPath()
ctx.restoreGState()

// Warm subtle golden rim border
ctx.saveGState()
ctx.setStrokeColor(NSColor(calibratedRed: 0.99, green: 0.84, blue: 0.36, alpha: 0.58).cgColor)
ctx.setLineWidth(2.5)
ctx.addPath(cardPath)
ctx.strokePath()
ctx.restoreGState()

// Main title: «Лапо-Місія»
drawCenteredText(
    "Лапо-Місія",
    font: roundedFont(size: 62, weight: .heavy),
    color: NSColor(calibratedRed: 1.0, green: 0.96, blue: 0.82, alpha: 1.0),
    centerX: cx,
    yTop: cardYTop + 22,
    shadowColor: NSColor(calibratedRed: 0.05, green: 0.08, blue: 0.20, alpha: 0.72),
    shadowBlur: 10,
    shadowOffsetY: 3
)

// Subtitle: «Перші кроки до читання українською»
drawCenteredText(
    "Перші кроки до читання українською",
    font: roundedFont(size: 22, weight: .semibold),
    color: NSColor(calibratedRed: 0.91, green: 0.96, blue: 1.0, alpha: 0.97),
    centerX: cx,
    yTop: cardYTop + 102,
    shadowColor: NSColor(calibratedRed: 0.04, green: 0.07, blue: 0.16, alpha: 0.55),
    shadowBlur: 6,
    shadowOffsetY: 2
)

// Symmetrically centered pair of feature pill badges
let pillFont = roundedFont(size: 18, weight: .bold)
let leftText = "Повністю офлайн"
let rightText = "Без реклами"
let leftW = (leftText as NSString).size(withAttributes: [.font: pillFont]).width + 36
let rightW = (rightText as NSString).size(withAttributes: [.font: pillFont]).width + 36
let pillGap: CGFloat = 16
let totalPillsW = leftW + pillGap + rightW
let leftX = cx - totalPillsW / 2.0
let rightX = leftX + leftW + pillGap
let pillYTop = cardYTop + 152
let pillH: CGFloat = 38

func drawPill(text: String, x: CGFloat, yTop: CGFloat, w: CGFloat, h: CGFloat, fill: NSColor, border: NSColor) {
    let pillRect = topRect(x, yTop, w, h)
    let pillPath = CGPath(roundedRect: pillRect, cornerWidth: h / 2.0, cornerHeight: h / 2.0, transform: nil)
    ctx.saveGState()
    ctx.setFillColor(fill.cgColor)
    ctx.addPath(pillPath)
    ctx.fillPath()
    ctx.setStrokeColor(border.cgColor)
    ctx.setLineWidth(1.5)
    ctx.addPath(pillPath)
    ctx.strokePath()
    ctx.restoreGState()
    drawCenteredText(
        text,
        font: pillFont,
        color: NSColor.white,
        centerX: x + w / 2.0,
        yTop: yTop + 7
    )
}

drawPill(
    text: leftText,
    x: leftX,
    yTop: pillYTop,
    w: leftW,
    h: pillH,
    fill: NSColor(calibratedRed: 0.22, green: 0.74, blue: 0.97, alpha: 0.30),
    border: NSColor(calibratedRed: 0.45, green: 0.85, blue: 1.0, alpha: 0.68)
)
drawPill(
    text: rightText,
    x: rightX,
    yTop: pillYTop,
    w: rightW,
    h: pillH,
    fill: NSColor(calibratedRed: 0.98, green: 0.75, blue: 0.14, alpha: 0.28),
    border: NSColor(calibratedRed: 0.99, green: 0.85, blue: 0.38, alpha: 0.72)
)

// Golden CTA pill with domain URL
let urlW: CGFloat = 376
let urlH: CGFloat = 50
let urlYTop = cardYTop + 216
let urlPillRect = topRect(cx - urlW / 2.0, urlYTop, urlW, urlH)
let urlPillPath = CGPath(roundedRect: urlPillRect, cornerWidth: urlH / 2.0, cornerHeight: urlH / 2.0, transform: nil)
ctx.saveGState()
ctx.setShadow(offset: CGSize(width: 0, height: -4), blur: 12, color: NSColor(calibratedRed: 0.0, green: 0.0, blue: 0.0, alpha: 0.35).cgColor)
ctx.setFillColor(NSColor(calibratedRed: 0.98, green: 0.78, blue: 0.18, alpha: 1.0).cgColor)
ctx.addPath(urlPillPath)
ctx.fillPath()
ctx.restoreGState()

drawCenteredText(
    "read.orbitatomlab.com",
    font: roundedFont(size: 25, weight: .heavy),
    color: NSColor(calibratedRed: 0.12, green: 0.15, blue: 0.26, alpha: 1.0),
    centerX: cx,
    yTop: urlYTop + 9
)

NSGraphicsContext.restoreGraphicsState()

guard let pngData = rep.representation(using: .png, properties: [:]) else {
    fputs("Failed to encode PNG\n", stderr)
    exit(1)
}

let outUrl = URL(fileURLWithPath: outPath)
try FileManager.default.createDirectory(at: outUrl.deletingLastPathComponent(), withIntermediateDirectories: true)
try pngData.write(to: outUrl)
print("Saved title card: \(outPath) (\(pngData.count / 1024) KB)")
