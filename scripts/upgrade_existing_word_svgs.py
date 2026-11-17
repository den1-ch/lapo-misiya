#!/usr/bin/env python3
"""
Upgrades existing word SVGs in shared-assets/svg/ with rich, adorable, child-friendly
cartoon artwork matching the premium Pixar/Bluey children's picture-book style.
Uses standard <path> elements on a 100x100 viewBox for full cross-platform compatibility.
"""

from pathlib import Path

UPGRADES = {}

# КІТ (Ginger Tabby Kitten)
UPGRADES["img_cat.svg"] = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="120" height="120">
  <!-- Body & Tail -->
  <path d="M50,72 C64,72 74,78 74,86 C74,90 26,90 26,86 C26,78 36,72 50,72 Z" fill="#FB923C" />
  <path d="M70,82 C78,82 86,76 86,66 C86,62 82,62 80,66 C80,72 76,76 68,76 Z" fill="#EA580C" />
  <!-- White Chest / Paws -->
  <path d="M42,80 C42,76 48,76 48,80 L48,88 C48,90 42,90 42,88 Z" fill="#FFFFFF" />
  <path d="M52,80 C52,76 58,76 58,80 L58,88 C58,90 52,90 52,88 Z" fill="#FFFFFF" />
  <!-- Ears -->
  <path d="M26,38 L20,14 L42,26 Z" fill="#EA580C" />
  <path d="M28,34 L24,20 L38,28 Z" fill="#FDA4AF" />
  <path d="M74,38 L80,14 L58,26 Z" fill="#EA580C" />
  <path d="M72,34 L76,20 L62,28 Z" fill="#FDA4AF" />
  <!-- Round Cute Head -->
  <path d="M50,28 C65,28 76,38 76,52 C76,66 65,74 50,74 C35,74 24,66 24,52 C24,38 35,28 50,28 Z" fill="#FB923C" />
  <!-- Forehead Tabby Stripes -->
  <path d="M50,30 L50,38" stroke="#C2410C" stroke-width="2.5" stroke-linecap="round" fill="none" />
  <path d="M43,32 L45,39" stroke="#C2410C" stroke-width="2" stroke-linecap="round" fill="none" />
  <path d="M57,32 L55,39" stroke="#C2410C" stroke-width="2" stroke-linecap="round" fill="none" />
  <!-- White Muzzle -->
  <path d="M50,54 C58,54 64,58 64,64 C64,68 58,70 50,70 C42,70 36,68 36,64 C36,58 42,54 50,54 Z" fill="#FFFFFF" />
  <!-- Pink Nose & Cute Mouth -->
  <path d="M47,56 C47,54 53,54 53,56 C53,58 51,60 50,60 C49,60 47,58 47,56 Z" fill="#F43F5E" />
  <path d="M50,60 L50,63 C48,65 45,65 43,63" stroke="#9A3412" stroke-width="1.8" stroke-linecap="round" fill="none" />
  <path d="M50,63 C52,65 55,65 57,63" stroke="#9A3412" stroke-width="1.8" stroke-linecap="round" fill="none" />
  <!-- Whiskers -->
  <path d="M36,60 L24,58" stroke="#EA580C" stroke-width="1.5" stroke-linecap="round" fill="none" />
  <path d="M36,63 L24,64" stroke="#EA580C" stroke-width="1.5" stroke-linecap="round" fill="none" />
  <path d="M64,60 L76,58" stroke="#EA580C" stroke-width="1.5" stroke-linecap="round" fill="none" />
  <path d="M64,63 L76,64" stroke="#EA580C" stroke-width="1.5" stroke-linecap="round" fill="none" />
  <!-- Big Sparkling Green-Blue Eyes -->
  <path d="M39,46 C41,46 43,48 43,51 C43,54 41,56 39,56 C37,56 35,54 35,51 C35,48 37,46 39,46 Z" fill="#0D9488" />
  <path d="M39,48 C40,48 41,49 41,51 C41,53 40,54 39,54 C38,54 37,53 37,51 C37,49 38,48 39,48 Z" fill="#1E293B" />
  <path d="M38,49 C39,49 39,50 39,50 C39,51 39,51 38,51 C38,51 37,51 37,50 C37,50 38,49 38,49 Z" fill="#FFFFFF" />
  <path d="M61,46 C63,46 65,48 65,51 C65,54 63,56 61,56 C59,56 57,54 57,51 C57,48 59,46 61,46 Z" fill="#0D9488" />
  <path d="M61,48 C62,48 63,49 63,51 C63,53 62,54 61,54 C60,54 59,53 59,51 C59,49 60,48 61,48 Z" fill="#1E293B" />
  <path d="M60,49 C61,49 61,50 61,50 C61,51 61,51 60,51 C60,51 59,51 59,50 C59,50 60,49 60,49 Z" fill="#FFFFFF" />
</svg>
"""

# ПЕС (Playful Golden Puppy)
UPGRADES["img_dog.svg"] = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="120" height="120">
  <!-- Body & Wagging Tail -->
  <path d="M50,70 C64,70 72,76 72,86 C72,90 28,90 28,86 C28,76 36,70 50,70 Z" fill="#D97706" />
  <path d="M70,78 C80,74 86,64 84,56 C82,54 78,58 78,64 C76,70 70,74 66,76 Z" fill="#B45309" />
  <!-- Paws with Toe Pads -->
  <path d="M40,80 C40,76 46,76 46,80 L46,88 C46,90 40,90 40,88 Z" fill="#FEF3C7" />
  <path d="M54,80 C54,76 60,76 60,80 L60,88 C60,90 54,90 54,88 Z" fill="#FEF3C7" />
  <!-- Soft Floppy Ears -->
  <path d="M28,34 C18,34 14,46 16,60 C18,66 26,66 28,58 C30,50 32,40 28,34 Z" fill="#92400E" />
  <path d="M72,34 C82,34 86,46 84,60 C82,66 74,66 72,58 C70,50 68,40 72,34 Z" fill="#92400E" />
  <!-- Puppy Head -->
  <path d="M50,26 C64,26 74,36 74,50 C74,64 64,72 50,72 C36,72 26,64 26,50 C26,36 36,26 50,26 Z" fill="#F59E0B" />
  <!-- Playful Eye Patch -->
  <path d="M60,34 C68,34 72,40 72,48 C72,54 66,56 60,56 C54,56 52,50 52,44 C52,38 54,34 60,34 Z" fill="#D97706" />
  <!-- White Cream Muzzle -->
  <path d="M50,48 C60,48 66,54 66,62 C66,68 58,70 50,70 C42,70 34,68 34,62 C34,54 40,48 50,48 Z" fill="#FEF3C7" />
  <!-- Cute Black Nose -->
  <path d="M46,52 C46,49 54,49 54,52 C54,56 51,58 50,58 C49,58 46,56 46,52 Z" fill="#1E293B" />
  <!-- Happy Open Mouth & Tongue -->
  <path d="M50,58 L50,62 C48,63 46,63 45,62" stroke="#451A03" stroke-width="1.8" stroke-linecap="round" fill="none" />
  <path d="M50,62 C52,63 54,63 55,62" stroke="#451A03" stroke-width="1.8" stroke-linecap="round" fill="none" />
  <path d="M47,63 C47,67 53,67 53,63 Z" fill="#F43F5E" />
  <!-- Big Happy Eyes with Twinkle -->
  <path d="M40,42 C42,42 44,44 44,47 C44,50 42,52 40,52 C38,52 36,50 36,47 C36,44 38,42 40,42 Z" fill="#1E293B" />
  <path d="M39,44 C40,44 41,45 41,46 C41,47 40,48 39,48 C38,48 37,47 37,46 C37,45 38,44 39,44 Z" fill="#FFFFFF" />
  <path d="M60,42 C62,42 64,44 64,47 C64,50 62,52 60,52 C58,52 56,50 56,47 C56,44 58,42 60,42 Z" fill="#1E293B" />
  <path d="M59,44 C60,44 61,45 61,46 C61,47 60,48 59,48 C58,48 57,47 57,46 C57,45 58,44 59,44 Z" fill="#FFFFFF" />
</svg>
"""

# СИР (Golden Swiss Cheese Wedge)
UPGRADES["img_cheese.svg"] = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="120" height="120">
  <!-- Cheese Top Wedge -->
  <path d="M16,46 L76,22 L86,46 Z" fill="#F59E0B" />
  <!-- Cheese Side Wall -->
  <path d="M16,46 L86,46 L84,78 C84,80 14,80 14,78 Z" fill="#FBBF24" />
  <!-- Cheese Back Face -->
  <path d="M76,22 L86,46 L84,78 L74,54 Z" fill="#D97706" />
  <!-- Round Cheese Holes with Depth Shadows -->
  <path d="M32,58 C37,58 40,62 40,66 C40,70 37,74 32,74 C27,74 24,70 24,66 C24,62 27,58 32,58 Z" fill="#D97706" />
  <path d="M32,60 C35,60 38,63 38,66 C38,68 36,70 34,70 C31,70 30,68 30,66 C30,63 31,60 32,60 Z" fill="#B45309" />
  <path d="M56,52 C60,52 63,55 63,59 C63,63 60,66 56,66 C52,66 49,63 49,59 C49,55 52,52 56,52 Z" fill="#D97706" />
  <path d="M70,64 C74,64 76,67 76,71 C76,75 74,77 70,77 C66,77 64,75 64,71 C64,67 66,64 70,64 Z" fill="#D97706" />
  <path d="M46,68 C49,68 51,70 51,73 C51,76 49,78 46,78 C43,78 41,76 41,73 C41,70 43,68 46,68 Z" fill="#D97706" />
  <!-- Glossy Highlights -->
  <path d="M20,48 L74,26 L68,32 L22,50 Z" fill="#FEF08A" fill-opacity="0.6" />
  <!-- Little Crumb -->
  <path d="M22,82 C24,82 25,83 25,84 C25,85 24,86 22,86 C20,86 19,85 19,84 C19,83 20,82 22,82 Z" fill="#F59E0B" />
</svg>
"""

# МЕД (Warm Honey Pot with Wooden Dipper)
UPGRADES["img_honey.svg"] = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="120" height="120">
  <!-- Wooden Honey Dipper Angle -->
  <path d="M68,14 L84,30 L80,34 L64,18 Z" fill="#D97706" />
  <path d="M58,24 C62,20 66,24 62,28 C58,32 54,28 58,24 Z" fill="#B45309" />
  <!-- Honey Pot Clay Body -->
  <path d="M30,42 C20,54 22,78 32,86 C42,92 58,92 68,86 C78,78 80,54 70,42 Z" fill="#C2410C" />
  <path d="M32,40 H68 C72,40 72,46 68,46 H32 C28,46 28,40 32,40 Z" fill="#9A3412" />
  <!-- Pot Label with Honeycomb Symbol -->
  <path d="M36,58 C36,54 64,54 64,58 L62,74 C62,76 38,76 38,74 Z" fill="#FEF3C7" />
  <!-- Little Honeycomb Hexagon on Label -->
  <path d="M50,60 L54,63 L54,68 L50,71 L46,68 L46,63 Z" fill="#F59E0B" />
  <!-- Dripping Sweet Honey from Rim -->
  <path d="M34,44 C34,44 40,54 44,52 C48,50 48,44 54,44 C60,44 60,56 64,54 C68,52 66,44 66,44 Z" fill="#FBBF24" />
  <!-- Golden Glowing Honey Drop -->
  <path d="M44,52 C44,52 41,58 44,60 C47,60 46,54 44,52 Z" fill="#FACC15" />
</svg>
"""

# ВОДА (Radiant Water Droplet Character)
UPGRADES["img_water.svg"] = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="120" height="120">
  <!-- Water Ripple Rings at Base -->
  <path d="M50,84 C66,84 78,87 78,90 C78,93 66,96 50,96 C34,96 22,93 22,90 C22,87 34,84 50,84 Z" fill="#BAE6FD" fill-opacity="0.6" />
  <path d="M50,86 C62,86 70,88 70,90 C70,92 62,94 50,94 C38,94 30,92 30,90 C30,88 38,86 50,86 Z" fill="#7DD3FC" />
  <!-- Glistening Water Teardrop Body -->
  <path d="M50,14 C50,14 22,48 22,66 C22,82 34,90 50,90 C66,90 78,82 78,66 C78,48 50,14 50,14 Z" fill="#0284C7" />
  <path d="M50,18 C50,18 26,48 26,66 C26,80 36,86 50,86 C64,86 74,80 74,66 C74,48 50,18 50,18 Z" fill="#38BDF8" />
  <!-- Glossy Reflection Highlight -->
  <path d="M34,44 C38,34 46,26 48,24 C46,30 38,40 36,54 C34,54 33,48 34,44 Z" fill="#FFFFFF" fill-opacity="0.85" />
  <!-- Cheerful Smiling Face -->
  <path d="M42,54 C43,54 45,56 45,58 C45,60 43,62 42,62 C40,62 39,60 39,58 C39,56 40,54 42,54 Z" fill="#0C4A6E" />
  <path d="M41,56 C42,56 42,57 42,57 C42,58 42,58 41,58 C41,58 40,58 40,57 C40,57 41,56 41,56 Z" fill="#FFFFFF" />
  <path d="M58,54 C60,54 61,56 61,58 C61,60 60,62 58,62 C57,62 55,60 55,58 C55,56 57,54 58,54 Z" fill="#0C4A6E" />
  <path d="M58,56 C59,56 59,57 59,57 C59,58 59,58 58,58 C58,58 57,58 57,57 C57,57 58,56 58,56 Z" fill="#FFFFFF" />
  <path d="M46,65 C48,68 52,68 54,65" stroke="#0C4A6E" stroke-width="2" stroke-linecap="round" fill="none" />
  <!-- Rosy Water Cheeks -->
  <path d="M36,60 C38,60 39,61 39,62 C39,64 38,65 36,65 C35,65 33,64 33,62 C33,61 35,60 36,60 Z" fill="#F472B6" fill-opacity="0.7" />
  <path d="M64,60 C66,60 67,61 67,62 C67,64 66,65 64,65 C63,65 61,64 61,62 C61,61 63,60 64,60 Z" fill="#F472B6" fill-opacity="0.7" />
</svg>
"""

# ЯМА (Adventure Sand Pit with Toy Shovel & Paw Print)
UPGRADES["img_pit.svg"] = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="120" height="120">
  <!-- Sand Mound Outer Rim -->
  <path d="M50,54 C72,54 88,64 88,74 C88,84 72,92 50,92 C28,92 12,84 12,74 C12,64 28,54 50,54 Z" fill="#D97706" />
  <!-- Deep Inner Pit Hole -->
  <path d="M50,60 C68,60 80,68 80,74 C80,80 68,86 50,86 C32,86 20,80 20,74 C20,68 32,60 50,60 Z" fill="#78350F" />
  <path d="M50,64 C64,64 74,70 74,74 C74,78 64,82 50,82 C36,82 26,78 26,74 C26,70 36,64 50,64 Z" fill="#451A03" />
  <!-- Little Paw Print in Sand -->
  <path d="M38,72 C41,72 43,74 43,76 C43,78 41,80 38,80 C36,80 34,78 34,76 C34,74 36,72 38,72 Z" fill="#FEF3C7" fill-opacity="0.7" />
  <path d="M35,69 C36,69 37,70 37,71 C37,72 36,73 35,73 C34,73 33,72 33,71 C33,70 34,69 35,69 Z" fill="#FEF3C7" fill-opacity="0.7" />
  <path d="M38,68 C39,68 40,69 40,70 C40,71 39,72 38,72 C37,72 36,71 36,70 C36,69 37,68 38,68 Z" fill="#FEF3C7" fill-opacity="0.7" />
  <path d="M41,69 C42,69 43,70 43,71 C43,72 42,73 41,73 C40,73 39,72 39,71 C39,70 40,69 41,69 Z" fill="#FEF3C7" fill-opacity="0.7" />
  <!-- Bright Toy Shovel Planted in Sand -->
  <path d="M62,18 L68,22 L54,58 L48,54 Z" fill="#F59E0B" />
  <!-- Shovel Handle D-Grip -->
  <path d="M64,14 C66,12 72,16 70,20 L68,22 L62,18 Z" fill="#EF4444" />
  <!-- Shovel Metal Scoop Blade -->
  <path d="M44,52 L56,60 L50,72 L38,64 Z" fill="#EF4444" />
  <!-- Golden Sand Grains -->
  <path d="M72,70 C74,70 75,71 75,72 C75,73 74,74 72,74 C71,74 70,73 70,72 C70,71 71,70 72,70 Z" fill="#FBBF24" />
</svg>
"""

# РИБА (Cute Clownfish with Bubbles)
UPGRADES["img_fish.svg"] = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="120" height="120">
  <!-- Rising Air Bubbles -->
  <path d="M22,24 C25,24 27,26 27,29 C27,32 25,34 22,34 C19,34 17,32 17,29 C17,26 19,24 22,24 Z" fill="#BAE6FD" />
  <path d="M28,14 C30,14 31,15 31,17 C31,19 30,20 28,20 C27,20 25,19 25,17 C25,15 27,14 28,14 Z" fill="#E0F2FE" />
  <!-- Tail Fin -->
  <path d="M74,50 C86,38 92,34 92,44 C90,50 86,52 86,52 C86,52 90,54 92,60 C92,70 86,66 74,54 Z" fill="#F97316" />
  <!-- Fish Body -->
  <path d="M22,52 C22,36 44,32 64,36 C76,38 80,48 80,52 C80,56 76,66 64,68 C44,72 22,68 22,52 Z" fill="#EA580C" />
  <!-- White Clownfish Stripes -->
  <path d="M42,34 C44,44 44,60 42,70 C46,70 48,68 48,68 C50,58 50,44 48,34 C46,34 44,34 42,34 Z" fill="#FFFFFF" />
  <path d="M62,37 C64,44 64,58 62,67 C65,65 66,64 66,64 C68,58 68,46 66,40 C65,39 63,38 62,37 Z" fill="#FFFFFF" />
  <!-- Side Fin -->
  <path d="M48,52 C54,50 60,54 58,60 C54,62 48,58 48,52 Z" fill="#F97316" />
  <!-- Big Friendly Smiling Eye -->
  <path d="M32,44 C35,44 37,46 37,49 C37,52 35,54 32,54 C29,54 27,52 27,49 C27,46 29,44 32,44 Z" fill="#1E293B" />
  <path d="M31,46 C32,46 33,47 33,48 C33,49 32,50 31,50 C30,50 29,49 29,48 C29,47 30,46 31,46 Z" fill="#FFFFFF" />
  <!-- Cute Fish Smile -->
  <path d="M23,54 C25,56 28,56 30,54" stroke="#7C2D12" stroke-width="2" stroke-linecap="round" fill="none" />
</svg>
"""

# СОВА (Friendly Forest Owl on Branch)
UPGRADES["img_owl.svg"] = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="120" height="120">
  <!-- Wooden Perch Branch with Leaf -->
  <path d="M14,84 C38,82 66,82 86,84 L86,88 C66,86 38,86 14,88 Z" fill="#78350F" />
  <path d="M72,82 C78,76 84,78 86,82 C82,84 76,84 72,82 Z" fill="#22C55E" />
  <!-- Little Owl Talons -->
  <path d="M40,82 C40,78 44,78 44,82 L44,86 C44,88 40,88 40,86 Z" fill="#F59E0B" />
  <path d="M56,82 C56,78 60,78 60,82 L60,86 C60,88 56,88 56,86 Z" fill="#F59E0B" />
  <!-- Owl Body & Feathered Tuft Ears -->
  <path d="M34,22 C34,16 28,18 26,24 C24,34 26,60 30,74 C36,84 64,84 70,74 C74,60 76,34 74,24 C72,18 66,16 66,22 C64,28 36,28 34,22 Z" fill="#854D0E" />
  <!-- Cream Feathered Belly -->
  <path d="M50,44 C62,44 68,52 68,66 C68,78 58,82 50,82 C42,82 32,78 32,66 C32,52 38,44 50,44 Z" fill="#FEF3C7" />
  <!-- Feather Heart Pattern -->
  <path d="M46,58 C48,56 52,56 54,58" stroke="#CA8A04" stroke-width="1.8" stroke-linecap="round" fill="none" />
  <path d="M42,66 C45,64 55,64 58,66" stroke="#CA8A04" stroke-width="1.8" stroke-linecap="round" fill="none" />
  <!-- Big Inquisitive Cartoon Eyes -->
  <path d="M38,34 C43,34 47,38 47,44 C47,50 43,54 38,54 C33,54 29,50 29,44 C29,38 33,34 38,34 Z" fill="#FFFFFF" />
  <path d="M39,40 C41,40 43,42 43,45 C43,48 41,50 39,50 C37,50 35,48 35,45 C35,42 37,40 39,40 Z" fill="#1E293B" />
  <path d="M38,42 C39,42 40,43 40,44 C40,45 39,46 38,46 C37,46 36,45 36,44 C36,43 37,42 38,42 Z" fill="#FFFFFF" />
  <path d="M62,34 C67,34 71,38 71,44 C71,50 67,54 62,54 C57,54 53,50 53,44 C53,38 57,34 62,34 Z" fill="#FFFFFF" />
  <path d="M61,40 C63,40 65,42 65,45 C65,48 63,50 61,50 C59,50 57,48 57,45 C57,42 59,40 61,40 Z" fill="#1E293B" />
  <path d="M60,42 C61,42 62,43 62,44 C62,45 61,46 60,46 C59,46 58,45 58,44 C58,43 59,42 60,42 Z" fill="#FFFFFF" />
  <!-- Cute Orange Beak -->
  <path d="M47,46 L53,46 L50,54 Z" fill="#F97316" />
</svg>
"""

# ЖАБА (Happy Frog on Water-Lily Pad)
UPGRADES["img_frog.svg"] = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="120" height="120">
  <!-- Round Green Lily Pad -->
  <path d="M50,74 C74,74 90,78 90,84 C90,90 74,94 50,94 C26,94 10,90 10,84 C10,78 26,74 50,74 Z" fill="#15803D" />
  <path d="M50,76 C70,76 84,80 84,84 C84,88 70,91 50,91 C30,91 16,88 16,84 C16,80 30,76 50,76 Z" fill="#22C55E" />
  <!-- Cute Frog Webbed Feet -->
  <path d="M28,82 C24,80 20,84 22,86 C24,88 28,86 28,82 Z" fill="#16A34A" />
  <path d="M72,82 C76,80 80,84 78,86 C76,88 72,86 72,82 Z" fill="#16A34A" />
  <!-- Frog Body & Belly -->
  <path d="M50,52 C64,52 74,60 74,74 C74,84 64,88 50,88 C36,88 26,84 26,74 C26,60 36,52 50,52 Z" fill="#16A34A" />
  <path d="M50,60 C60,60 66,66 66,74 C66,82 58,84 50,84 C42,84 34,82 34,74 C34,66 40,60 50,60 Z" fill="#BBF7D0" />
  <!-- Big Bulging Eyes on Top -->
  <path d="M34,26 C41,26 46,31 46,38 C46,45 41,50 34,50 C27,50 22,45 22,38 C22,31 27,26 34,26 Z" fill="#16A34A" />
  <path d="M34,30 C39,30 42,33 42,38 C42,43 39,46 34,46 C29,46 26,43 26,38 C26,33 29,30 34,30 Z" fill="#FFFFFF" />
  <path d="M35,35 C37,35 39,37 39,39 C39,41 37,43 35,43 C33,43 31,41 31,39 C31,37 33,35 35,35 Z" fill="#1E293B" />
  <path d="M34,36 C35,36 36,37 36,38 C36,39 35,40 34,40 C33,40 32,39 32,38 C32,37 33,36 34,36 Z" fill="#FFFFFF" />
  <path d="M66,26 C73,26 78,31 78,38 C78,45 73,50 66,50 C59,50 54,45 54,38 C54,31 59,26 66,26 Z" fill="#16A34A" />
  <path d="M66,30 C71,30 74,33 74,38 C74,43 71,46 66,46 C61,46 58,43 58,38 C58,33 61,30 66,30 Z" fill="#FFFFFF" />
  <path d="M65,35 C67,35 69,37 69,39 C69,41 67,43 65,43 C63,43 61,41 61,39 C61,37 63,35 65,35 Z" fill="#1E293B" />
  <path d="M64,36 C65,36 66,37 66,38 C66,39 65,40 64,40 C63,40 62,39 62,38 C62,37 63,36 64,36 Z" fill="#FFFFFF" />
  <!-- Wide Cheerful Frog Smile -->
  <path d="M34,54 C44,62 56,62 66,54" stroke="#14532D" stroke-width="2.5" stroke-linecap="round" fill="none" />
  <!-- Rosy Cheeks -->
  <path d="M30,52 C32,52 34,54 34,56 C34,58 32,59 30,59 C28,59 26,58 26,56 C26,54 28,52 30,52 Z" fill="#FCA5A5" />
  <path d="M70,52 C72,52 74,54 74,56 C74,58 72,59 70,59 C68,59 66,58 66,56 C66,54 68,52 70,52 Z" fill="#FCA5A5" />
</svg>
"""

def main():
    target_dir = Path("shared-assets/svg")
    for fname, content in UPGRADES.items():
        out_path = target_dir / fname
        out_path.write_text(content.strip() + "\n", encoding="utf-8")
        print(f"Upgraded {out_path} ({len(content)} bytes)")

if __name__ == "__main__":
    main()
