-- Disposable debug profile only. The second launch continues the previously saved world.
Events.OnGameBoot.Add(function()
    local f=getFileReader("security-continue.txt",false)
    if f then
        local name=f:readLine()
        f:close()
        Events.OnMainMenuEnter.Add(function() MainScreen.continueLatestSave("Sandbox",name) end)
    else
        debugScenarios.SecurityTrial={name="Home security",forceLaunch=true,startLoc={x=10835,y=10144,z=0},
            setSandbox=function() SandboxVars.Zombies=6 end,onStart=function() end}
        getDebugOptions():setBoolean("DebugScenario.ForceLaunch",true)
    end
end)
Events.OnGameStart.Add(function()
    getPlayer():setInvisible(true)
    getPlayer():setGodMod(true)
    local function tick()
        if ModData.getOrCreate("CJSecurityProbe").hp then
            assert(SecurityGameProbe.continued(getPlayer()),"Continue failed")
            print("WILDPROBE CONTINUE PASS")
        else
            local result=SecurityGameProbe.tick(getPlayer())
            assert(result,"missing security result")
            if result==0 then return end
            save(true)
            local f=getFileWriter("security-continue.txt",true,false)
            f:write(getWorld():getWorld())
            f:close()
            print("WILDPROBE SAVE PASS")
        end
        Events.OnTick.Remove(tick)
    end
    Events.OnTick.Add(tick)
end)
