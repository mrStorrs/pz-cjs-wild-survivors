-- Run by itself in a disposable profile with the Java KitingTrial probe installed.
Events.OnGameBoot.Add(function()
    debugScenarios.KitingTrial = {
        name="Kiting trial",forceLaunch=true,startLoc={x=10835,y=10144,z=0},
        setSandbox=function() SandboxVars.Zombies=6; SandboxVars.ZombieLore.Toughness=2 end,
        onStart=function()
            getPlayer():setInvisible(true)
            getPlayer():setGodMod(true)
            local function tick()
                local result=KitingTrial.tick(getPlayer())
                assert(result and result>=0,"four-zombie trial failed")
                if result==1 then
                    print("WILDPROBE PASS")
                    Events.OnTick.Remove(tick)
                end
            end
            Events.OnTick.Add(tick)
        end
    }
    getDebugOptions():setBoolean("DebugScenario.ForceLaunch",true)
end)
