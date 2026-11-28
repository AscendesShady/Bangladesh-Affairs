const chooseLayer=async(page,layer)=>{
 const picker=page.locator('#map-layer-select');
 if(await picker.isVisible())await picker.selectOption(layer);
 else await page.locator(`[data-layer=${layer}]`).click();
};
module.exports={chooseLayer};
