-- Shows the Mora icon at the prices of the crystal packs and the Blessing in the 7.3.0 client, which
-- writes the price of these products as plain text.
if GrasscutterMoraPrice then return end
local U = CS.UnityEngine
local canvas = U.GameObject.Find("/Canvas")
if canvas == nil then return end

-- The event below is only known to scripts after one of them has used a real canvas.
local parts = canvas:GetComponents(typeof(U.Component))
for i = 0, parts.Length - 1 do
  if tostring(parts[i]:GetType()):find("UnityEngine.Canvas:", 1, true) then
    local known = parts[i].scaleFactor
  end
end

local function gone(object) return object == nil or object:Equals(nil) end

-- Mora is not among the currencies above these pages, so a hidden copy of that display loads its icon.
local loader, mora
local function load(page)
  local parts = page.gameObject:GetComponents(typeof(U.Component))
  for i = 0, parts.Length - 1 do
    if tostring(parts[i]):find("MonoMallPage)", 1, true) then
      loader = U.Object.Instantiate(parts[i].shopMatierialItem, page, false)
      loader.transform.localScale = U.Vector3(0, 0, 0) -- nothing is loaded while it is inactive
      loader:SetActive(true)
    end
  end
  parts = loader:GetComponents(typeof(U.Component))
  for i = 0, parts.Length - 1 do
    if tostring(parts[i]):find("MonoShopMaterial)", 1, true) then
      parts[i]:UpdateShopMaterial(CS.JCKAHBINCGH(202, 0))
      mora = parts[i].imgIcon
    end
  end
end

local function amount(text)
  return text:GetComponent(typeof(U.UI.Text)).text:match("^(.+) Mora$")
end

-- A crystal pack has the price label of ordinary goods too, only hidden.
local function pack(card)
  local real = card:Find("GrpPrice/Price_RM")
  local normal = card:Find("GrpPrice/Price_CM")
  if real == nil or normal == nil or not real.gameObject.activeSelf then return end
  local number = amount(real:Find("Text"))
  if number == nil then return end
  normal:Find("Icon"):GetComponent(typeof(U.UI.Image)).sprite = mora.sprite
  normal:Find("Text"):GetComponent(typeof(U.UI.Text)).text = number
  real.gameObject:SetActive(false)
  normal.gameObject:SetActive(true)
end

-- The large price of the Blessing gets the icon behind the number.
local function blessing(text)
  local number = amount(text)
  if number == nil then return end
  text:GetComponent(typeof(U.UI.Text)).text = number
  if text:Find("Mora") ~= nil then return end
  local icon = U.Object.Instantiate(mora.gameObject)
  icon.name = "Mora"
  icon.transform:SetParent(text, false)
  local place = icon:GetComponent(typeof(U.RectTransform))
  place.anchorMin = U.Vector2(1, 0.5)
  place.anchorMax = U.Vector2(1, 0.5)
  place.pivot = U.Vector2(0, 0.5)
  place.sizeDelta = U.Vector2(88, 88)
  place.anchoredPosition = U.Vector2(8, 0)
  icon:SetActive(true)
end

local pages
local wait = 0
local function look()
  if wait > 0 then
    wait = wait - 1
    return
  end
  if gone(pages) then
    wait = 60
    local found = U.GameObject.Find("/Canvas/Pages")
    if found ~= nil then pages = found.transform end
    return
  end
  local page = pages:Find("MallPage")
  if page == nil then return end
  if gone(loader) then load(page) end
  if gone(mora) or gone(mora.sprite) or mora.sprite.name ~= "UI_ItemIcon_202" then return end
  local panels = page:Find("GrpMall/MallShowPanel")
  local cards = panels:Find("MallShowPanel_Recharge(Clone)/ScrollView/Content")
  if cards ~= nil then
    for i = 0, cards.childCount - 1 do pack(cards:GetChild(i)) end
  end
  local gifts = panels:Find("MallShowPanel_GiftPackage(Clone)/Package_1/Content/MallPackage_Container(Clone)")
  local price = gifts ~= nil and gifts:Find("MallPackage_MonthlyCard(Clone)/Price/Text")
  if price then blessing(price) end
end
U.Canvas.willRenderCanvases("+", function()
  -- After an error it tries again a little later, not in every frame.
  if not pcall(look) then wait = 60 end
end)
GrasscutterMoraPrice = true
