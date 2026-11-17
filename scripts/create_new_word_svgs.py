#!/usr/bin/env python3
"""
Generates 10 child-friendly cartoon vector SVGs for new words & family members:
  - img_lion.svg (ЛЕВ)
  - img_whale.svg (КИТ)
  - img_fox.svg (ЛИС)
  - img_crayfish.svg (РАК)
  - img_juice.svg (СІК)
  - img_wasp.svg (ОСА)
  - img_mom.svg (МАМА)
  - img_dad.svg (ТАТО)
  - img_grandma.svg (БАБА)
  - img_grandpa.svg (ДІДО)

All graphics use pure standard <path> elements with absolute coordinates on a 100x100
viewBox, ensuring 100% compatibility with both WebKit/Safari SVG and Android VectorDrawable XML.
"""

from pathlib import Path

SVGS = {}

# 1. ЛЕВ (Lion Cub)
SVGS["img_lion.svg"] = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="120" height="120">
  <!-- Fluffy Scalloped Mane -->
  <path d="M50,14 C56,14 62,17 66,22 C72,21 78,25 80,31 C86,34 88,41 87,48 C91,54 90,62 85,67 C87,74 83,81 77,84 C72,89 64,89 59,88 C54,92 46,92 41,88 C36,89 28,89 23,84 C17,81 13,74 15,67 C10,62 9,54 13,48 C12,41 14,34 20,31 C22,25 28,21 34,22 C38,17 44,14 50,14 Z" fill="#D97706" />
  <path d="M50,19 C55,19 60,22 63,26 C68,25 73,28 75,33 C80,36 81,42 80,47 C83,52 82,59 78,63 C80,69 76,75 71,77 C67,81 60,81 56,80 C52,83 48,83 44,80 C40,81 33,81 29,77 C24,75 20,69 22,63 C18,59 17,52 20,47 C19,42 20,36 25,33 C27,28 32,25 37,26 C40,22 45,19 50,19 Z" fill="#F59E0B" />
  <!-- Rounded Ears -->
  <path d="M28,30 C24,24 30,16 37,20 C38,26 33,32 28,30 Z" fill="#D97706" />
  <path d="M29,28 C26,24 30,19 35,21 C36,25 32,29 29,28 Z" fill="#FDA4AF" />
  <path d="M72,30 C76,24 70,16 63,20 C62,26 67,32 72,30 Z" fill="#D97706" />
  <path d="M71,28 C74,24 70,19 65,21 C64,25 68,29 71,28 Z" fill="#FDA4AF" />
  <!-- Golden Head -->
  <path d="M50,26 C63,26 73,36 73,49 C73,63 62,72 50,72 C38,72 27,63 27,49 C27,36 37,26 50,26 Z" fill="#FBBF24" />
  <!-- Soft Cream Muzzle -->
  <path d="M50,47 C58,47 64,52 64,59 C64,65 58,69 50,69 C42,69 36,65 36,59 C36,52 42,47 50,47 Z" fill="#FEF3C7" />
  <!-- Nose & Mouth -->
  <path d="M46,52 C46,50 54,50 54,52 C54,55 51,57 50,57 C49,57 46,55 46,52 Z" fill="#B45309" />
  <path d="M50,57 L50,62 C48,64 45,64 43,62" stroke="#92400E" stroke-width="2" stroke-linecap="round" fill="none" />
  <path d="M50,62 C52,64 55,64 57,62" stroke="#92400E" stroke-width="2" stroke-linecap="round" fill="none" />
  <!-- Big Friendly Sparkle Eyes -->
  <path d="M40,43 C42,43 44,45 44,48 C44,51 42,53 40,53 C38,53 36,51 36,48 C36,45 38,43 40,43 Z" fill="#1E293B" />
  <path d="M39,45 C40,45 41,46 41,47 C41,48 40,49 39,49 C38,49 37,48 37,47 C37,46 38,45 39,45 Z" fill="#FFFFFF" />
  <path d="M60,43 C62,43 64,45 64,48 C64,51 62,53 60,53 C58,53 56,51 56,48 C56,45 58,43 60,43 Z" fill="#1E293B" />
  <path d="M59,45 C60,45 61,46 61,47 C61,48 60,49 59,49 C58,49 57,48 57,47 C57,46 58,45 59,45 Z" fill="#FFFFFF" />
  <!-- Rosy Cheeks -->
  <path d="M32,54 C34,54 36,56 36,58 C36,60 34,61 32,61 C30,61 28,60 28,58 C28,56 30,54 32,54 Z" fill="#FCA5A5" fill-opacity="0.6" />
  <path d="M68,54 C70,54 72,56 72,58 C72,60 70,61 68,61 C66,61 64,60 64,58 C64,56 66,54 68,54 Z" fill="#FCA5A5" fill-opacity="0.6" />
  <!-- Cute Front Paws -->
  <path d="M34,80 C34,74 42,74 42,80 L42,86 C42,89 34,89 34,86 Z" fill="#FBBF24" />
  <path d="M37,82 L37,86" stroke="#D97706" stroke-width="1.5" stroke-linecap="round" fill="none" />
  <path d="M39,82 L39,86" stroke="#D97706" stroke-width="1.5" stroke-linecap="round" fill="none" />
  <path d="M58,80 C58,74 66,74 66,80 L66,86 C66,89 58,89 58,86 Z" fill="#FBBF24" />
  <path d="M61,82 L61,86" stroke="#D97706" stroke-width="1.5" stroke-linecap="round" fill="none" />
  <path d="M63,82 L63,86" stroke="#D97706" stroke-width="1.5" stroke-linecap="round" fill="none" />
</svg>
"""

# 2. КИТ (Blue Whale)
SVGS["img_whale.svg"] = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="120" height="120">
  <!-- Playful Water Spout -->
  <path d="M38,36 C38,24 30,16 26,18 C28,14 36,12 40,20 C42,12 48,12 50,18 C52,14 58,16 56,22 C52,26 42,28 40,36 Z" fill="#38BDF8" />
  <path d="M26,14 C27,12 30,13 30,15 C29,17 26,16 26,14 Z" fill="#7DD3FC" />
  <path d="M54,12 C55,10 58,11 58,13 C57,15 54,14 54,12 Z" fill="#7DD3FC" />
  <!-- Smooth Whale Body -->
  <path d="M14,54 C14,38 34,36 52,38 C68,40 82,48 88,52 C94,46 95,43 96,44 C96,52 92,57 88,60 C92,64 96,69 95,72 C94,72 88,68 84,62 C74,66 64,74 48,74 C30,74 14,68 14,54 Z" fill="#0284C7" />
  <!-- Light Curved Underbelly -->
  <path d="M16,56 C22,66 34,72 48,72 C60,72 70,66 78,60 C66,66 50,68 36,66 C24,64 18,59 16,56 Z" fill="#E0F2FE" />
  <!-- Underbelly Grooves -->
  <path d="M28,62 C36,66 46,67 56,66" stroke="#BAE6FD" stroke-width="1.6" stroke-linecap="round" fill="none" />
  <path d="M32,66 C39,69 48,70 56,69" stroke="#BAE6FD" stroke-width="1.6" stroke-linecap="round" fill="none" />
  <!-- Flipper Fin -->
  <path d="M42,56 C44,64 50,69 56,68 C58,67 54,61 48,56 Z" fill="#0369A1" />
  <!-- Big Friendly Smiling Eye -->
  <path d="M25,48 C27,48 29,50 29,53 C29,56 27,58 25,58 C23,58 21,56 21,53 C21,50 23,48 25,48 Z" fill="#1E293B" />
  <path d="M24,50 C25,50 26,51 26,52 C26,53 25,54 24,54 C23,54 22,53 22,52 C22,51 23,50 24,50 Z" fill="#FFFFFF" />
  <!-- Sweet Smile -->
  <path d="M17,56 C20,60 25,60 28,58" stroke="#0C4A6E" stroke-width="2" stroke-linecap="round" fill="none" />
  <!-- Rosy Cheek -->
  <path d="M30,55 C32,55 34,57 34,59 C34,61 32,62 30,62 C28,62 26,61 26,59 C26,57 28,55 30,55 Z" fill="#FDA4AF" fill-opacity="0.7" />
</svg>
"""

# 3. ЛИС (Fox Cub)
SVGS["img_fox.svg"] = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="120" height="120">
  <!-- Bushy Tail Behind with White Tip -->
  <path d="M56,66 C68,64 84,68 88,54 C92,42 82,34 76,40 C70,46 72,56 56,66 Z" fill="#EA580C" />
  <path d="M82,38 C86,34 91,40 88,48 C85,52 80,48 82,38 Z" fill="#FFFFFF" />
  <!-- Big Pointy Ears -->
  <path d="M24,42 L20,16 L44,32 Z" fill="#EA580C" />
  <path d="M25,38 L22,22 L38,33 Z" fill="#FFEDD5" />
  <path d="M76,42 L80,16 L56,32 Z" fill="#EA580C" />
  <path d="M75,38 L78,22 L62,33 Z" fill="#FFEDD5" />
  <!-- Fox Body -->
  <path d="M36,64 C36,54 64,54 64,64 L66,84 C66,88 34,88 34,84 Z" fill="#EA580C" />
  <path d="M44,64 C44,58 56,58 56,64 L58,80 C58,84 42,84 42,80 Z" fill="#FFFFFF" />
  <!-- Head Silhouette -->
  <path d="M50,30 C64,30 76,40 76,52 C76,64 62,72 50,72 C38,72 24,64 24,52 C24,40 36,30 50,30 Z" fill="#EA580C" />
  <!-- White Fluffy Cheeks & Muzzle -->
  <path d="M50,52 C58,52 74,58 74,66 C74,70 64,72 50,72 C36,72 26,70 26,66 C26,58 42,52 50,52 Z" fill="#FFFFFF" />
  <!-- Little Black Nose -->
  <path d="M47,60 C47,58 53,58 53,60 C53,62 51,64 50,64 C49,64 47,62 47,60 Z" fill="#1E293B" />
  <path d="M50,64 L50,67 C48,68 46,68 45,67" stroke="#1E293B" stroke-width="1.8" stroke-linecap="round" fill="none" />
  <path d="M50,67 C52,68 54,68 55,67" stroke="#1E293B" stroke-width="1.8" stroke-linecap="round" fill="none" />
  <!-- Cheerful Bright Eyes -->
  <path d="M38,46 C40,46 42,48 42,51 C42,54 40,56 38,56 C36,56 34,54 34,51 C34,48 36,46 38,46 Z" fill="#1E293B" />
  <path d="M37,48 C38,48 39,49 39,50 C39,51 38,52 37,52 C36,52 35,51 35,50 C35,49 36,48 37,48 Z" fill="#FFFFFF" />
  <path d="M62,46 C64,46 66,48 66,51 C66,54 64,56 62,56 C60,56 58,54 58,51 C58,48 60,46 62,46 Z" fill="#1E293B" />
  <path d="M61,48 C62,48 63,49 63,50 C63,51 62,52 61,52 C60,52 59,51 59,50 C59,49 60,48 61,48 Z" fill="#FFFFFF" />
  <!-- Cute Front Paws -->
  <path d="M40,82 C40,78 46,78 46,82 L46,86 C46,88 40,88 40,86 Z" fill="#C2410C" />
  <path d="M54,82 C54,78 60,78 60,82 L60,86 C60,88 54,88 54,86 Z" fill="#C2410C" />
</svg>
"""

# 4. РАК (Crayfish / Friendly Crab)
SVGS["img_crayfish.svg"] = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="120" height="120">
  <!-- Antennae / Whiskers -->
  <path d="M44,30 C38,18 26,16 16,18" stroke="#DC2626" stroke-width="2" stroke-linecap="round" fill="none" />
  <path d="M56,30 C62,18 74,16 84,18" stroke="#DC2626" stroke-width="2" stroke-linecap="round" fill="none" />
  <!-- Big Friendly Rounded Claws -->
  <!-- Left Claw & Arm -->
  <path d="M34,48 C24,46 16,42 16,32 C16,22 26,20 32,26 C36,30 36,38 34,48 Z" fill="#EF4444" />
  <path d="M22,26 C18,30 22,38 26,36 C30,34 30,28 26,24 C24,24 23,25 22,26 Z" fill="#F87171" />
  <path d="M28,42 C32,44 36,46 38,50" stroke="#DC2626" stroke-width="3" stroke-linecap="round" fill="none" />
  <!-- Right Claw & Arm -->
  <path d="M66,48 C76,46 84,42 84,32 C84,22 74,20 68,26 C64,30 64,38 66,48 Z" fill="#EF4444" />
  <path d="M78,26 C82,30 78,38 74,36 C70,34 70,28 74,24 C76,24 77,25 78,26 Z" fill="#F87171" />
  <path d="M72,42 C68,44 64,46 62,50" stroke="#DC2626" stroke-width="3" stroke-linecap="round" fill="none" />
  <!-- Segmented Tail -->
  <path d="M42,66 C42,62 58,62 58,66 L56,74 C56,76 44,76 44,74 Z" fill="#DC2626" />
  <path d="M44,74 C44,71 56,71 56,74 L54,82 C54,84 46,84 46,82 Z" fill="#B91C1C" />
  <!-- Tail Fan Fins -->
  <path d="M50,82 C44,82 38,88 40,92 C46,92 50,86 50,82 Z" fill="#EF4444" />
  <path d="M50,82 C56,82 62,88 60,92 C54,92 50,86 50,82 Z" fill="#EF4444" />
  <path d="M50,82 C47,85 47,93 50,94 C53,93 53,85 50,82 Z" fill="#DC2626" />
  <!-- Main Carapace / Shell -->
  <path d="M50,32 C62,32 68,42 68,54 C68,64 60,68 50,68 C40,68 32,64 32,54 C32,42 38,32 50,32 Z" fill="#EF4444" />
  <path d="M50,38 C58,38 62,44 62,52 C62,58 56,62 50,62 C44,62 38,58 38,52 C38,44 42,38 50,38 Z" fill="#F87171" />
  <!-- Little Walking Legs -->
  <path d="M34,56 C28,58 26,64 24,68" stroke="#DC2626" stroke-width="2" stroke-linecap="round" fill="none" />
  <path d="M34,62 C28,66 26,72 26,76" stroke="#DC2626" stroke-width="2" stroke-linecap="round" fill="none" />
  <path d="M66,56 C72,58 74,64 76,68" stroke="#DC2626" stroke-width="2" stroke-linecap="round" fill="none" />
  <path d="M66,62 C72,66 74,72 74,76" stroke="#DC2626" stroke-width="2" stroke-linecap="round" fill="none" />
  <!-- Big Cartoon Eyes on Stalks -->
  <path d="M42,28 C46,28 48,32 48,36 C48,40 46,42 42,42 C38,42 36,40 36,36 C36,32 38,28 42,28 Z" fill="#FFFFFF" />
  <path d="M43,33 C44,33 46,35 46,37 C46,39 44,40 43,40 C42,40 40,39 40,37 C40,35 42,33 43,33 Z" fill="#1E293B" />
  <path d="M42,35 C43,35 43,36 43,37 C43,38 42,38 42,38 C41,38 41,37 41,37 C41,36 41,35 42,35 Z" fill="#FFFFFF" />
  <path d="M58,28 C62,28 64,32 64,36 C64,40 62,42 58,42 C54,42 52,40 52,36 C52,32 54,28 58,28 Z" fill="#FFFFFF" />
  <path d="M57,33 C58,33 60,35 60,37 C60,39 58,40 57,40 C56,40 54,39 54,37 C54,35 56,33 57,33 Z" fill="#1E293B" />
  <path d="M56,35 C57,35 57,36 57,37 C57,38 56,38 56,38 C55,38 55,37 55,37 C55,36 55,35 56,35 Z" fill="#FFFFFF" />
  <!-- Sweet Smile -->
  <path d="M46,54 C48,57 52,57 54,54" stroke="#7F1D1D" stroke-width="2" stroke-linecap="round" fill="none" />
</svg>
"""

# 5. СІК (Juice Carton with Straw)
SVGS["img_juice.svg"] = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="120" height="120">
  <!-- Striped Bendy Drinking Straw -->
  <path d="M58,36 L66,18 L76,14" stroke="#FFFFFF" stroke-width="6" stroke-linecap="round" stroke-linejoin="round" fill="none" />
  <path d="M60,32 L62,28" stroke="#EF4444" stroke-width="6" stroke-linecap="butt" fill="none" />
  <path d="M64,24 L66,20" stroke="#EF4444" stroke-width="6" stroke-linecap="butt" fill="none" />
  <path d="M70,16 L74,15" stroke="#EF4444" stroke-width="6" stroke-linecap="butt" fill="none" />
  <!-- Splash Droplets -->
  <path d="M78,24 C79,22 82,23 82,25 C81,27 78,26 78,24 Z" fill="#F97316" />
  <path d="M70,8 C71,6 74,7 74,9 C73,11 70,10 70,8 Z" fill="#F59E0B" />
  <!-- Carton Gabled Top -->
  <path d="M30,38 L50,28 L70,38 L50,42 Z" fill="#D97706" />
  <path d="M30,38 L50,42 L50,34 L30,30 Z" fill="#F59E0B" />
  <!-- Juice Box Body -->
  <path d="M30,38 L70,38 L68,86 C68,88 32,88 32,86 Z" fill="#F59E0B" />
  <!-- Side Shadow for 3D Feel -->
  <path d="M62,38 L70,38 L68,86 L60,86 Z" fill="#D97706" fill-opacity="0.35" />
  <!-- Fresh Orange Slice Emblem on Box -->
  <path d="M50,62 C58,62 64,68 64,74 C64,75 36,75 36,74 C36,68 42,62 50,62 Z" fill="#EA580C" />
  <path d="M50,64 C56,64 61,69 61,73 C61,74 39,74 39,73 C39,69 44,64 50,64 Z" fill="#FDBA74" />
  <path d="M50,65 C55,65 59,69 59,73 L41,73 C41,69 45,65 50,65 Z" fill="#F97316" />
  <!-- Little Green Leaf -->
  <path d="M50,56 C56,52 60,56 58,60 C52,60 50,56 50,56 Z" fill="#22C55E" />
  <!-- Sweet Strawberry Badge -->
  <path d="M42,50 C40,46 46,46 46,50 C46,54 42,56 42,56 C42,56 38,54 38,50 C38,46 42,46 42,50 Z" fill="#EF4444" />
  <!-- Glossy Highlight Streak -->
  <path d="M34,42 L38,42 L40,84 L36,84 Z" fill="#FFFFFF" fill-opacity="0.35" />
</svg>
"""

# 6. ОСА (Cute Friendly Wasp / Bee)
SVGS["img_wasp.svg"] = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="120" height="120">
  <!-- Soft Translucent Wings Behind -->
  <path d="M44,40 C38,20 22,22 22,34 C22,44 38,48 44,44 Z" fill="#BAE6FD" fill-opacity="0.8" />
  <path d="M42,38 C38,24 26,26 26,34 C26,40 38,44 42,38 Z" fill="#F0F9FF" fill-opacity="0.6" />
  <path d="M56,40 C62,20 78,22 78,34 C78,44 62,48 56,44 Z" fill="#BAE6FD" fill-opacity="0.8" />
  <path d="M58,38 C62,24 74,26 74,34 C74,40 62,44 58,38 Z" fill="#F0F9FF" fill-opacity="0.6" />
  <!-- Curled Cute Antennae -->
  <path d="M44,28 C42,18 36,16 34,18 C32,20 36,24 40,24" stroke="#451A03" stroke-width="2" stroke-linecap="round" fill="none" />
  <path d="M56,28 C58,18 64,16 66,18 C68,20 64,24 60,24" stroke="#451A03" stroke-width="2" stroke-linecap="round" fill="none" />
  <!-- Striped Chubby Body -->
  <path d="M50,42 C64,42 72,52 72,66 C72,80 62,88 50,88 C38,88 28,80 28,66 C28,52 36,42 50,42 Z" fill="#FACC15" />
  <!-- Chocolate Brown Velvet Stripes -->
  <path d="M31,54 C36,52 64,52 69,54 L69,60 C64,58 36,58 31,60 Z" fill="#451A03" />
  <path d="M29,66 C35,64 65,64 71,66 L70,72 C65,70 35,70 30,72 Z" fill="#451A03" />
  <path d="M34,78 C40,76 60,76 66,78 L63,84 C58,82 42,82 37,84 Z" fill="#451A03" />
  <!-- Friendly Head -->
  <path d="M50,22 C60,22 66,28 66,38 C66,48 58,54 50,54 C42,54 34,48 34,38 C34,28 40,22 50,22 Z" fill="#FDE047" />
  <!-- Big Dark Sparkly Eyes -->
  <path d="M42,32 C44,32 46,34 46,37 C46,40 44,42 42,42 C40,42 38,40 38,37 C38,34 40,32 42,32 Z" fill="#1E293B" />
  <path d="M41,34 C42,34 43,35 43,36 C43,37 42,38 41,38 C40,38 39,37 39,36 C39,35 40,34 41,34 Z" fill="#FFFFFF" />
  <path d="M58,32 C60,32 62,34 62,37 C62,40 60,42 58,42 C56,42 54,40 54,37 C54,34 56,32 58,32 Z" fill="#1E293B" />
  <path d="M57,34 C58,34 59,35 59,36 C59,37 58,38 57,38 C56,38 55,37 55,36 C55,35 56,34 57,34 Z" fill="#FFFFFF" />
  <!-- Rosy Cheeks & Sweet Smile -->
  <path d="M36,40 C38,40 40,41 40,43 C40,45 38,46 36,46 C34,46 32,45 32,43 C32,41 34,40 36,40 Z" fill="#FDA4AF" />
  <path d="M64,40 C66,40 68,41 68,43 C68,45 66,46 64,46 C62,46 60,45 60,43 C60,41 62,40 64,40 Z" fill="#FDA4AF" />
  <path d="M46,44 C48,47 52,47 54,44" stroke="#451A03" stroke-width="1.8" stroke-linecap="round" fill="none" />
  <!-- Holding Little Daisy Flower -->
  <path d="M50,60 C48,58 46,60 48,62 C50,64 52,62 50,60 Z" fill="#FFFFFF" />
  <path d="M50,60 C52,58 54,60 52,62 C50,64 48,62 50,60 Z" fill="#FFFFFF" />
  <path d="M50,60 C49,60 51,60 50,61 Z" fill="#F59E0B" />
</svg>
"""

# 7. МАМА (Loving Mother Portrait)
SVGS["img_mom.svg"] = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="120" height="120">
  <!-- Soft Wavy Hair (Back) -->
  <path d="M50,16 C66,16 78,26 78,44 C78,60 74,74 72,82 C68,78 64,74 64,68 C64,60 70,52 70,44 C70,30 62,22 50,22 C38,22 30,30 30,44 C30,52 36,60 36,68 C36,74 32,78 28,82 C26,74 22,60 22,44 C22,26 34,16 50,16 Z" fill="#78350F" />
  <!-- Floral Hairpin -->
  <path d="M28,28 C26,26 28,22 31,23 C34,24 33,28 30,29 Z" fill="#FB7185" />
  <path d="M30,26 C30,25 31,25 31,26 C31,27 30,27 30,26 Z" fill="#FDE047" />
  <!-- Warm Cozy Sweater -->
  <path d="M26,84 C26,76 38,72 50,72 C62,72 74,76 74,84 L76,92 C76,94 24,94 24,92 Z" fill="#F43F5E" />
  <path d="M44,72 C44,76 56,76 56,72 Z" fill="#FED7AA" />
  <!-- Warm Friendly Face -->
  <path d="M50,26 C62,26 70,36 70,48 C70,62 60,70 50,70 C40,70 30,62 30,48 C30,36 38,26 50,26 Z" fill="#FED7AA" />
  <!-- Hair Framing Face (Front) -->
  <path d="M32,36 C38,26 50,24 64,28 C68,36 68,46 66,50 C62,40 54,32 42,32 C36,32 32,34 32,36 Z" fill="#9A3412" />
  <!-- Gentle Kind Eyes with Soft Lashes -->
  <path d="M38,44 C40,42 45,42 47,44" stroke="#1E293B" stroke-width="2" stroke-linecap="round" fill="none" />
  <path d="M42,45 C43,45 44,46 44,47 C44,48 43,49 42,49 C41,49 40,48 40,47 C40,46 41,45 42,45 Z" fill="#1E293B" />
  <path d="M53,44 C55,42 60,42 62,44" stroke="#1E293B" stroke-width="2" stroke-linecap="round" fill="none" />
  <path d="M58,45 C59,45 60,46 60,47 C60,48 59,49 58,49 C57,49 56,48 56,47 C56,46 57,45 58,45 Z" fill="#1E293B" />
  <!-- Rosy Cheeks -->
  <path d="M34,51 C36,51 38,53 38,55 C38,57 36,58 34,58 C32,58 30,57 30,55 C30,53 32,51 34,51 Z" fill="#FDA4AF" fill-opacity="0.75" />
  <path d="M66,51 C68,51 70,53 70,55 C70,57 68,58 66,58 C64,58 62,57 62,55 C62,53 64,51 66,51 Z" fill="#FDA4AF" fill-opacity="0.75" />
  <!-- Sweet Loving Smile -->
  <path d="M44,58 C47,62 53,62 56,58" stroke="#E11D48" stroke-width="2.2" stroke-linecap="round" fill="none" />
</svg>
"""

# 8. ТАТО (Cheerful Father Portrait)
SVGS["img_dad.svg"] = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="120" height="120">
  <!-- Neat Dark Hair (Back) -->
  <path d="M50,16 C66,16 74,24 74,38 L74,48 C70,44 68,36 68,30 C68,22 60,20 50,20 C40,20 32,22 32,30 C32,36 30,44 26,48 L26,38 C26,24 34,16 50,16 Z" fill="#451A03" />
  <!-- Warm Friendly Face -->
  <path d="M50,24 C62,24 70,34 70,48 C70,62 62,70 50,70 C38,70 30,62 30,48 C30,34 38,24 50,24 Z" fill="#FED7AA" />
  <!-- Stylish Hair Front Part -->
  <path d="M28,30 C34,18 52,18 68,24 C72,28 72,34 70,38 C66,28 54,24 40,26 C34,26 30,28 28,30 Z" fill="#78350F" />
  <!-- Cozy Blue Polo Sweater -->
  <path d="M24,84 C24,74 36,70 50,70 C64,70 76,74 76,84 L78,92 C78,94 22,94 22,92 Z" fill="#2563EB" />
  <!-- White Polo Collar -->
  <path d="M42,70 L50,78 L58,70 L50,73 Z" fill="#FFFFFF" />
  <!-- Friendly Eyebrows & Smiling Eyes -->
  <path d="M38,40 C41,38 45,39 47,41" stroke="#451A03" stroke-width="2.2" stroke-linecap="round" fill="none" />
  <path d="M42,45 C44,45 45,47 45,48 C45,50 44,51 42,51 C40,51 39,50 39,48 C39,47 40,45 42,45 Z" fill="#1E293B" />
  <path d="M53,41 C55,39 59,38 62,40" stroke="#451A03" stroke-width="2.2" stroke-linecap="round" fill="none" />
  <path d="M58,45 C60,45 61,47 61,48 C61,50 60,51 58,51 C56,51 55,50 55,48 C55,47 56,45 58,45 Z" fill="#1E293B" />
  <!-- Cheerful Warm Smile -->
  <path d="M44,58 C47,62 53,62 56,58" stroke="#9A3412" stroke-width="2.4" stroke-linecap="round" fill="none" />
  <path d="M34,52 C36,52 38,54 38,55 C38,57 36,58 34,58 C32,58 30,57 30,55 C30,54 32,52 34,52 Z" fill="#FCA5A5" fill-opacity="0.5" />
  <path d="M66,52 C68,52 70,54 70,55 C70,57 68,58 66,58 C64,58 62,57 62,55 C62,54 64,52 66,52 Z" fill="#FCA5A5" fill-opacity="0.5" />
</svg>
"""

# 9. БАБА (Sweet Grandmother Portrait)
SVGS["img_grandma.svg"] = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="120" height="120">
  <!-- Silver Hair Bun on Top -->
  <path d="M50,10 C57,10 62,14 62,20 C62,24 57,26 50,26 C43,26 38,24 38,20 C38,14 43,10 50,10 Z" fill="#CBD5E1" />
  <!-- Cozy Silver-Gray Hair -->
  <path d="M50,18 C66,18 76,28 76,46 C76,56 70,64 68,66 C68,54 66,34 50,34 C34,34 32,54 32,66 C30,64 24,56 24,46 C24,28 34,18 50,18 Z" fill="#E2E8F0" />
  <!-- Warm Face -->
  <path d="M50,28 C62,28 68,38 68,50 C68,64 60,70 50,70 C40,70 32,64 32,50 C32,38 38,28 50,28 Z" fill="#FED7AA" />
  <!-- Lavender Shawl with Golden Brooch -->
  <path d="M22,86 C22,76 34,72 50,72 C66,72 78,76 78,86 L80,94 C80,95 20,95 20,94 Z" fill="#A855F7" />
  <path d="M50,76 C52,76 54,78 54,80 C54,82 52,84 50,84 C48,84 46,82 46,80 C46,78 48,76 50,76 Z" fill="#FBBF24" />
  <!-- Cute Round Glasses Perched on Nose -->
  <path d="M34,44 C34,40 40,40 44,40 C48,40 48,48 44,48 C40,48 34,48 34,44 Z" stroke="#D97706" stroke-width="2" fill="#FFFFFF" fill-opacity="0.3" />
  <path d="M56,44 C56,40 60,40 66,40 C70,40 70,48 66,48 C62,48 56,48 56,44 Z" stroke="#D97706" stroke-width="2" fill="#FFFFFF" fill-opacity="0.3" />
  <path d="M48,44 L56,44" stroke="#D97706" stroke-width="2" stroke-linecap="round" fill="none" />
  <!-- Kind Twinkling Eyes Behind Glasses -->
  <path d="M41,44 C42,43 44,43 45,45" stroke="#1E293B" stroke-width="2" stroke-linecap="round" fill="none" />
  <path d="M59,45 C60,43 62,43 63,44" stroke="#1E293B" stroke-width="2" stroke-linecap="round" fill="none" />
  <!-- Rosy Cheeks -->
  <path d="M33,52 C35,52 37,54 37,56 C37,58 35,59 33,59 C31,59 29,58 29,56 C29,54 31,52 33,52 Z" fill="#FDA4AF" fill-opacity="0.8" />
  <path d="M67,52 C69,52 71,54 71,56 C71,58 69,59 67,59 C65,59 63,58 63,56 C63,54 65,52 67,52 Z" fill="#FDA4AF" fill-opacity="0.8" />
  <!-- Sweet Grandmother Smile -->
  <path d="M44,58 C47,62 53,62 56,58" stroke="#E11D48" stroke-width="2.2" stroke-linecap="round" fill="none" />
</svg>
"""

# 10. ДІДО (Cheerful Grandfather Portrait)
SVGS["img_grandpa.svg"] = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="120" height="120">
  <!-- Silver-Gray Hair on Sides -->
  <path d="M50,20 C64,20 74,26 74,42 C74,54 70,62 68,64 C66,54 66,36 50,36 C34,36 34,54 32,64 C30,62 26,54 26,42 C26,26 36,20 50,20 Z" fill="#CBD5E1" />
  <!-- Cozy Warm Face -->
  <path d="M50,26 C62,26 68,36 68,50 C68,64 60,70 50,70 C40,70 32,64 32,50 C32,36 38,26 50,26 Z" fill="#FED7AA" />
  <!-- Cozy Emerald Cardigan -->
  <path d="M22,86 C22,76 34,72 50,72 C66,72 78,76 78,86 L80,94 C80,95 20,95 20,94 Z" fill="#059669" />
  <path d="M44,72 L50,86 L56,72 Z" fill="#F8FAFC" />
  <!-- Kind Smiling Eyes with Laugh Lines -->
  <path d="M38,42 C41,40 45,40 47,43" stroke="#475569" stroke-width="2.2" stroke-linecap="round" fill="none" />
  <path d="M42,46 C44,46 45,47 45,48 C45,50 44,51 42,51 C40,51 39,50 39,48 C39,47 40,46 42,46 Z" fill="#1E293B" />
  <path d="M53,43 C55,40 59,40 62,42" stroke="#475569" stroke-width="2.2" stroke-linecap="round" fill="none" />
  <path d="M58,46 C60,46 61,47 61,48 C61,50 60,51 58,51 C56,51 55,50 55,48 C55,47 56,46 58,46 Z" fill="#1E293B" />
  <!-- Fluffy White/Gray Mustache -->
  <path d="M50,56 C46,52 36,54 34,60 C36,64 44,64 50,58 Z" fill="#E2E8F0" />
  <path d="M50,56 C54,52 64,54 66,60 C64,64 56,64 50,58 Z" fill="#E2E8F0" />
  <!-- Cheerful Grandpa Smile Peeking Out -->
  <path d="M46,62 C48,65 52,65 54,62" stroke="#9A3412" stroke-width="2" stroke-linecap="round" fill="none" />
  <!-- Rosy Cheeks -->
  <path d="M32,50 C34,50 36,52 36,54 C36,56 34,57 32,57 C30,57 28,56 28,54 C28,52 30,50 32,50 Z" fill="#FCA5A5" fill-opacity="0.6" />
  <path d="M68,50 C70,50 72,52 72,54 C72,56 70,57 68,57 C66,57 64,56 64,54 C64,52 66,50 68,50 Z" fill="#FCA5A5" fill-opacity="0.6" />
</svg>
"""

def main():
    target_dir = Path("shared-assets/svg")
    target_dir.mkdir(parents=True, exist_ok=True)
    for fname, content in SVGS.items():
        out_path = target_dir / fname
        out_path.write_text(content.strip() + "\n", encoding="utf-8")
        print(f"Created {out_path} ({len(content)} bytes)")

if __name__ == "__main__":
    main()
