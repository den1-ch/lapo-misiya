#!/usr/bin/env python3
"""
Regenerates:
  - img_dad.svg: tailored exactly to the user's uploaded portrait (stylish rectangular glasses,
                 distinctive front fringe strands, kind eyes, neat jaw stubble, blue crewneck T-shirt,
                 matching the cartoon proportions of img_mom.svg).
  - img_grandpa.svg: an endearing, charming storybook Ukrainian grandfather (cozy tweed flat cap / картуз,
                     soft silver side hair, twinkling laugh-line eyes, lush friendly silver-white mustache,
                     rosy cheeks, cozy emerald wool cardigan with buttons).
"""

from pathlib import Path

DAD_SVG = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="120" height="120">
  <!-- Dark Hair Mass (Back) -->
  <path d="M50,14 C66,14 75,22 75,36 L75,50 C71,46 69,38 69,30 C69,20 60,18 50,18 C40,18 31,20 31,30 C31,38 29,46 25,50 L25,36 C25,22 34,14 50,14 Z" fill="#3B2213" />

  <!-- Ears -->
  <path d="M26,46 C23,46 23,54 26,56 Z" fill="#FDBA74" />
  <path d="M74,46 C77,46 77,54 74,56 Z" fill="#FDBA74" />

  <!-- Broad Friendly Face -->
  <path d="M50,22 C64,22 73,30 73,46 C73,62 65,72 50,72 C35,72 27,62 27,46 C27,30 36,22 50,22 Z" fill="#FED7AA" />

  <!-- Subtle Neat Stubble Along Jaw & Chin -->
  <path d="M30,56 C30,66 38,72 50,72 C62,72 70,66 70,56 C70,64 62,70 50,70 C38,70 30,64 30,56 Z" fill="#B45309" fill-opacity="0.22" />
  <path d="M46,67 C48,68 52,68 54,67 C54,69 46,69 46,67 Z" fill="#B45309" fill-opacity="0.30" />

  <!-- Textured Hair & Forehead Fringe (Bangs matching user portrait) -->
  <path d="M26,30 C34,17 50,16 70,22 C74,26 74,34 71,38 C67,28 55,22 42,24 C34,25 28,28 26,30 Z" fill="#52311C" />
  <!-- Forehead Bang Strands (Likeness to drawing) -->
  <path d="M46,24 C48,32 47,38 45,41 C47,38 49,32 48,24 Z" fill="#3B2213" />
  <path d="M49,24 C51,33 53,38 52,41 C53,37 54,32 52,24 Z" fill="#3B2213" />
  <path d="M38,26 C41,31 42,36 40,38 C42,35 43,30 40,25 Z" fill="#52311C" />
  <path d="M56,25 C58,30 60,34 62,37 C61,33 60,29 58,25 Z" fill="#52311C" />

  <!-- Blue Crewneck T-Shirt (Matching drawing) -->
  <path d="M22,82 C22,74 34,70 50,70 C66,70 78,74 78,82 L80,94 C80,95 20,95 20,94 Z" fill="#2563EB" />
  <!-- Crewneck Collar Ribbing -->
  <path d="M40,70 C40,78 60,78 60,70 C57,75 43,75 40,70 Z" fill="#1D4ED8" />
  <path d="M42,70 C42,76 58,76 58,70 C56,74 44,74 42,70 Z" fill="#DBEAFE" />

  <!-- Kind Dark Eyebrows -->
  <path d="M35,39 C39,37 44,38 46,40" stroke="#2D180B" stroke-width="2.4" stroke-linecap="round" fill="none" />
  <path d="M54,40 C56,38 61,37 65,39" stroke="#2D180B" stroke-width="2.4" stroke-linecap="round" fill="none" />

  <!-- Glasses Lenses (Light transparent reflection) -->
  <path d="M34,42 H47 V53 H34 Z" fill="#FFFFFF" fill-opacity="0.32" />
  <path d="M53,42 H66 V53 H53 Z" fill="#FFFFFF" fill-opacity="0.32" />

  <!-- Dark Rectangular Glasses Frames (Matching the photo) -->
  <!-- Left Rim -->
  <path d="M33,41 H48 C49,41 49,42 49,43 V52 C49,54 47,55 45,55 H36 C34,55 32,54 32,52 V43 C32,42 32,41 33,41 Z" stroke="#1E293B" stroke-width="2.4" stroke-linejoin="round" fill="none" />
  <!-- Right Rim -->
  <path d="M52,41 H67 C68,41 68,42 68,43 V52 C68,54 66,55 64,55 H55 C53,55 51,54 51,52 V43 C51,42 51,41 52,41 Z" stroke="#1E293B" stroke-width="2.4" stroke-linejoin="round" fill="none" />
  <!-- Glasses Bridge -->
  <path d="M48,43 C50,42 50,42 52,43" stroke="#1E293B" stroke-width="2.4" stroke-linecap="round" fill="none" />
  <!-- Glasses Temples to Ears -->
  <path d="M32,43 L26,44" stroke="#1E293B" stroke-width="2" stroke-linecap="round" fill="none" />
  <path d="M68,43 L74,44" stroke="#1E293B" stroke-width="2" stroke-linecap="round" fill="none" />

  <!-- Kind Smiling Eyes Behind Glasses -->
  <path d="M41,45 C43,45 44,47 44,49 C44,51 43,52 41,52 C39,52 38,51 38,49 C38,47 39,45 41,45 Z" fill="#1E293B" />
  <path d="M40,47 C41,47 41,48 41,48 C41,49 41,49 40,49 C40,49 39,49 39,48 C39,48 40,47 40,47 Z" fill="#FFFFFF" />
  <path d="M59,45 C61,45 62,47 62,49 C62,51 61,52 59,52 C57,52 56,51 56,49 C56,47 57,45 59,45 Z" fill="#1E293B" />
  <path d="M58,47 C59,47 59,48 59,48 C59,49 59,49 58,49 C58,49 57,49 57,48 C57,48 58,47 58,47 Z" fill="#FFFFFF" />

  <!-- Nose (Strong, friendly bridge) -->
  <path d="M50,44 L50,54 C48,56 46,55 45,55" stroke="#9A3412" stroke-width="1.8" stroke-linecap="round" fill="none" />
  <path d="M50,54 C52,56 54,55 55,55" stroke="#9A3412" stroke-width="1.8" stroke-linecap="round" fill="none" />

  <!-- Warm Rosy Cheeks -->
  <path d="M33,52 C35,52 37,54 37,56 C37,57 35,58 33,58 C31,58 30,57 30,56 C30,54 31,52 33,52 Z" fill="#FCA5A5" fill-opacity="0.45" />
  <path d="M67,52 C69,52 71,54 71,56 C71,57 69,58 67,58 C65,58 63,57 63,56 C63,54 65,52 67,52 Z" fill="#FCA5A5" fill-opacity="0.45" />

  <!-- Warm Kind Smile -->
  <path d="M43,61 C47,64 53,64 57,61" stroke="#9A3412" stroke-width="2.2" stroke-linecap="round" fill="none" />
</svg>
"""

GRANDPA_SVG = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="120" height="120">
  <!-- Silver-Gray Hair on Sides (Back) -->
  <path d="M26,38 C23,38 22,46 25,54 C27,56 31,54 31,48 C31,42 29,38 26,38 Z" fill="#CBD5E1" />
  <path d="M74,38 C77,38 78,46 75,54 C73,56 69,54 69,48 C69,42 71,38 74,38 Z" fill="#CBD5E1" />

  <!-- Warm Rounded Face -->
  <path d="M50,26 C64,26 72,36 72,50 C72,64 62,72 50,72 C38,72 28,64 28,50 C28,36 36,26 50,26 Z" fill="#FED7AA" />

  <!-- Charming Cozy Tweed Flat Cap / Картуз -->
  <!-- Cap Crown -->
  <path d="M50,14 C66,14 77,20 78,30 C78,33 72,35 50,35 C28,35 22,33 22,30 C23,20 34,14 50,14 Z" fill="#78350F" />
  <path d="M50,17 C64,17 73,22 74,29 C66,28 34,28 26,29 C27,22 36,17 50,17 Z" fill="#92400E" />
  <!-- Cap Button Top -->
  <path d="M50,13 C52,13 53,14 53,15 C53,16 52,17 50,17 C48,17 47,16 47,15 C47,14 48,13 50,13 Z" fill="#451A03" />
  <!-- Cap Visor / Peak -->
  <path d="M24,30 C34,26 66,26 76,30 C77,33 72,35 50,36 C28,35 23,33 24,30 Z" fill="#451A03" />

  <!-- Cozy Emerald Green Knitted Cardigan -->
  <path d="M22,84 C22,74 34,70 50,70 C66,70 78,74 78,84 L80,94 C80,95 20,95 20,94 Z" fill="#059669" />
  <!-- Cream Shirt Collar Peeking Out -->
  <path d="M42,70 L50,78 L58,70 L50,72 Z" fill="#FEF3C7" />
  <!-- Cardigan Button Placket & Golden Buttons -->
  <path d="M47,78 H53 V94 H47 Z" fill="#047857" />
  <path d="M50,81 C51,81 52,82 52,83 C52,84 51,85 50,85 C49,85 48,84 48,83 C48,82 49,81 50,81 Z" fill="#FBBF24" />
  <path d="M50,88 C51,88 52,89 52,90 C52,91 51,92 50,92 C49,92 48,91 48,90 C48,89 49,88 50,88 Z" fill="#FBBF24" />

  <!-- Bushy Soft Silver Eyebrows -->
  <path d="M36,40 C39,37 45,38 47,41" stroke="#E2E8F0" stroke-width="3" stroke-linecap="round" fill="none" />
  <path d="M53,41 C55,38 61,37 64,40" stroke="#E2E8F0" stroke-width="3" stroke-linecap="round" fill="none" />

  <!-- Kind Twinkling Eyes with Laugh Lines -->
  <path d="M38,46 C40,44 43,44 45,46" stroke="#1E293B" stroke-width="2.4" stroke-linecap="round" fill="none" />
  <path d="M42,48 C43,48 44,49 44,50 C44,51 43,52 42,52 C41,52 40,51 40,50 C40,49 41,48 42,48 Z" fill="#1E293B" />
  <path d="M55,46 C57,44 60,44 62,46" stroke="#1E293B" stroke-width="2.4" stroke-linecap="round" fill="none" />
  <path d="M58,48 C59,48 60,49 60,50 C60,51 59,52 58,52 C57,52 56,51 56,50 C56,49 57,48 58,48 Z" fill="#1E293B" />

  <!-- Nose -->
  <path d="M50,46 C48,53 47,55 50,56 C53,55 52,53 50,46 Z" fill="#FDBA74" />

  <!-- Fluffy Friendly Silver-White Mustache -->
  <path d="M50,56 C46,52 34,54 34,61 C34,66 45,66 50,59 Z" fill="#F1F5F9" />
  <path d="M50,56 C54,52 66,54 66,61 C66,66 55,66 50,59 Z" fill="#F1F5F9" />
  <path d="M42,60 C44,61 47,61 50,58 C53,61 56,61 58,60" stroke="#CBD5E1" stroke-width="1.2" stroke-linecap="round" fill="none" />

  <!-- Rosy Cheeks -->
  <path d="M30,52 C32,52 34,54 34,56 C34,58 32,59 30,59 C28,59 26,58 26,56 C26,54 28,52 30,52 Z" fill="#FDA4AF" fill-opacity="0.75" />
  <path d="M70,52 C72,52 74,54 74,56 C74,58 72,59 70,59 C68,59 66,58 66,56 C66,54 68,52 70,52 Z" fill="#FDA4AF" fill-opacity="0.75" />

  <!-- Sweet Happy Smile (Peeking from mustache) -->
  <path d="M45,63 C47,66 53,66 55,63" stroke="#B91C1C" stroke-width="2" stroke-linecap="round" fill="none" />
</svg>
"""

def main():
    target_dir = Path("shared-assets/svg")
    (target_dir / "img_dad.svg").write_text(DAD_SVG.strip() + "\n", encoding="utf-8")
    (target_dir / "img_grandpa.svg").write_text(GRANDPA_SVG.strip() + "\n", encoding="utf-8")
    print("Regenerated img_dad.svg and img_grandpa.svg successfully!")

if __name__ == "__main__":
    main()
