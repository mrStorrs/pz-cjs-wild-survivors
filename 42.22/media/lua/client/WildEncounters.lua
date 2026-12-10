if isClient() or isServer() then return end

Events.EveryTenMinutes.Add(function()
    CJSWildEncounters.check(getPlayer())
end)
Events.OnMainMenuEnter.Add(function()
    CJSWildEncounters.reset()
end)
Events.OnSave.Add(function()
    CJSWildEncounters.save()
end)
Events.OnGameStart.Add(function()
    CJSWildEncounters.resume(getPlayer())
end)
