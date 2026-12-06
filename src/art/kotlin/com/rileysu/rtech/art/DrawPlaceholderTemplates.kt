package com.rileysu.rtech.art

import kotlin.io.path.Path

/** Entry point of `drawPlaceholderTemplates`: takes the templates folder and fills in missing templates. */
fun main(args: Array<String>) {
    require(args.size == 1) { "usage: DrawPlaceholderTemplates <templates folder>" }
    val report = PlaceholderTemplates.drawMissing(Path(args.single()))
    report.drawn.forEach { println("drew ${it.path}") }
    report.kept.forEach { println("kept ${it.path}") }
}
